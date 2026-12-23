package com.ssafy.mapmates.service;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.CompanionDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.mate.ApplicationItemRow;
import com.ssafy.mapmates.dto.mate.ApplicationRow;
import com.ssafy.mapmates.dto.mate.ApplicationState;
import com.ssafy.mapmates.dto.mate.ApplicationStatus;
import com.ssafy.mapmates.dto.mate.ApplicationStatusResponse;
import com.ssafy.mapmates.dto.mate.CompanionResponse;
import com.ssafy.mapmates.dto.mate.CompleteResponse;
import com.ssafy.mapmates.dto.mate.ReceivedApplicationResponse;
import com.ssafy.mapmates.dto.mate.SelectedCost;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

import lombok.RequiredArgsConstructor;

/** 받은 요청, 수락·거절, 확정 동행의 취소·완료 (D4~D8). */
@Service
@RequiredArgsConstructor
public class CompanionService {
    /** 일정이 끝나고 이 날수 안에 두 사람이 모두 완료하지 않으면 NOT_COMPLETED 가 된다. */
    static final int COMPLETE_WINDOW_DAYS = 7;
    private static final String POST_OPEN = "OPEN";
    private static final String KRW = "KRW";

    private final CompanionDao companionDao;
    private final MemberDao memberDao;
    private final MileageService mileageService;

    // ---- D4 받은 요청 ----

    @Transactional(readOnly = true)
    public PageResponse<ReceivedApplicationResponse> getReceived(int hostId, String status, Integer postId, Integer page, Integer size) {
        if (status != null && ApplicationStatus.parse(status) == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "status 값이 올바르지 않아요");
        }
        Paging paging = Paging.of(page, size);
        List<ApplicationRow> rows = companionDao.findReceived(hostId, status, postId, paging.size(), paging.offset());
        Map<Integer, List<ApplicationItemRow>> items = itemsOf(rows);

        List<ReceivedApplicationResponse> result = rows.stream().map(row -> {
            List<ApplicationItemRow> picked = items.getOrDefault(row.getApplicationId(), List.of());
            String message = row.getMessage() == null || row.getMessage().isBlank() ? null : row.getMessage();
            return new ReceivedApplicationResponse(
                    row.getApplicationId(), row.getPostId(), row.getPostTitle(), row.getStatus(),
                    picked.stream().map(ApplicationItemRow::getPlanItemId).toList(), items(picked), message,
                    localTime(row.getCreatedAtUtc(), row.getTimeZone()), counterpart(row),
                    row.getMatchResultId() == null ? null
                            : new ReceivedApplicationResponse.Match(row.getScoreFinal(), row.getMatchResultId()));
        }).toList();
        return PageResponse.of(result, paging, companionDao.countReceived(hostId, status, postId));
    }

    // ---- D5 수락·거절 ----

    @Transactional
    public ApplicationStatusResponse reject(int hostId, int applicationId) {
        requireHost(hostId, applicationId);
        if (companionDao.rejectIfPending(applicationId) == 0) throw new ApiException(ErrorCode.APPLICATION_NOT_PENDING);
        return new ApplicationStatusResponse(applicationId, ApplicationStatus.REJECTED.name());
    }

    /**
     * 수락. 요청을 보낸 뒤 상황이 바뀌었을 수 있어 조건을 모두 다시 본다.
     * 하나라도 어기면 예외를 던져 앞에서 바꾼 것까지 함께 되돌린다.
     * 격리 수준을 READ_COMMITTED 로 낮춘 이유: 기본값(REPEATABLE READ)은 잠금을 기다리기 전에 찍은 스냅샷으로 읽어서,
     * 먼저 끝난 다른 수락이 만든 확정 일정이 보이지 않는다.
     */
    @Transactional(isolation = Isolation.READ_COMMITTED)
    public ApplicationStatusResponse accept(int hostId, int applicationId) {
        ApplicationState before = requireHost(hostId, applicationId);
        // 같은 사람이 낀 수락은 두 회원을 잠가 차례로 처리하고, 잠근 뒤의 상태로 판단한다
        lockParticipantsAndPlan(before);
        ApplicationState state = requireState(applicationId);

        if (companionDao.acceptIfPending(applicationId) == 0) throw new ApiException(ErrorCode.APPLICATION_NOT_PENDING);

        if (!POST_OPEN.equals(state.getPostStatus()) || state.isDeadlinePassed()) throw new ApiException(ErrorCode.POST_CLOSED);
        if (!Member.ACTIVE.equals(state.getApplicantStatus())) throw new ApiException(ErrorCode.COUNTERPART_INACTIVE);
        if (companionDao.existsBlockBetween(state.getHostId(), state.getApplicantId())) {
            throw new ApiException(ErrorCode.BLOCKED_RELATION);
        }
        checkPostConditions(state);
        // 만료 배치는 주기로 돌아서, 그 전에는 이미 시작한 일정이 담긴 요청이 대기로 남아 있을 수 있다
        if (companionDao.countStartedItems(applicationId) > 0) throw new ApiException(ErrorCode.PLAN_ITEM_STARTED);
        // 고른 일정에 모두 자리가 있어야 한다. 일정 행을 잠근 뒤라 다른 수락이 그 사이에 채울 수 없다 (D45).
        int selected = companionDao.countSelectedItems(applicationId);
        if (selected == 0 || companionDao.countOpenSelectedItems(applicationId) != selected) {
            throw new ApiException(ErrorCode.SLOT_FULL);
        }
        if (companionDao.countScheduleConflicts(applicationId, state.getHostId(), state.getApplicantId()) > 0) {
            throw new ApiException(ErrorCode.SCHEDULE_CONFLICT);
        }
        companionDao.closeFullSelectedItems(applicationId);
        // 정원이 찬 일정을 고른 다른 대기 요청은 더 수락될 수 없으니 만료한다. 취소(D7)로 다시 열리면 새로 요청한다.
        companionDao.expireOtherPendingOnSelectedItems(state.getPostId(), applicationId);
        companionDao.closePostIfFull(state.getPostId());
        return new ApplicationStatusResponse(applicationId, ApplicationStatus.ACCEPTED.name());
    }

    /** 모집글에 적힌 필수 조건: 선호 성별과 최대 예산. 확인할 수 없으면 충족한 것으로 보지 않는다. */
    private void checkPostConditions(ApplicationState state) {
        if (state.getPreferredGender() != null && !state.getPreferredGender().equals(state.getApplicantGender())) {
            throw new ApiException(ErrorCode.HARD_CONDITION_MISMATCH);
        }
        if (state.getMaxBudgetKrw() == null) return;
        SelectedCost cost = companionDao.sumSelectedCost(state.getId());
        // 원화가 아닌 일정은 환산 기준이 없어 예산을 비교하지 않는다
        if (cost == null || !KRW.equals(cost.getCurrency())) return;
        if (cost.getUnknownCount() > 0 || cost.getTotalCost() > state.getMaxBudgetKrw()) {
            throw new ApiException(ErrorCode.HARD_CONDITION_MISMATCH);
        }
    }

    /**
     * 잠금 순서는 항상 회원 행(id 작은 순) -> 일정 행이다.
     * 회원 행은 한 사람이 여러 모집글에서 겹치는 일을, 일정 행은 같은 모집글 안에서 겹치는 일
     * (일정 수정 B4, 모집글 수정·종료·삭제 C4~C6, 요청 D1)을 차례로 처리하게 한다.
     */
    private void lockParticipantsAndPlan(ApplicationState state) {
        memberDao.lockForUpdate(List.of(state.getHostId(), state.getApplicantId()));
        companionDao.lockPlan(state.getPlanId());
    }

    private ApplicationState requireHost(int hostId, int applicationId) {
        ApplicationState state = requireState(applicationId);
        if (state.getHostId() != hostId) throw new ApiException(ErrorCode.FORBIDDEN, "내 모집글에 온 요청만 처리할 수 있어요");
        return state;
    }

    // ---- D6 확정 동행 목록 ----

    @Transactional(readOnly = true)
    public PageResponse<CompanionResponse> getCompanions(int memberId, String status, Integer page, Integer size) {
        ApplicationStatus wanted = status == null ? ApplicationStatus.ACCEPTED : ApplicationStatus.parse(status);
        if (wanted != ApplicationStatus.ACCEPTED && wanted != ApplicationStatus.COMPLETED && wanted != ApplicationStatus.NOT_COMPLETED) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "status 는 ACCEPTED, COMPLETED, NOT_COMPLETED 중 하나예요");
        }
        Paging paging = Paging.of(page, size);
        List<ApplicationRow> rows = companionDao.findCompanions(memberId, wanted.name(), paging.size(), paging.offset());
        Map<Integer, List<ApplicationItemRow>> items = itemsOf(rows);

        List<CompanionResponse> result = rows.stream()
                .map(row -> companion(row, memberId, wanted, items.getOrDefault(row.getApplicationId(), List.of())))
                .toList();
        return PageResponse.of(result, paging, companionDao.countCompanions(memberId, wanted.name()));
    }

    private CompanionResponse companion(ApplicationRow row, int me, ApplicationStatus status, List<ApplicationItemRow> items) {
        boolean host = row.getHostId() == me;
        boolean myDone = host ? row.isHostDone() : row.isMateDone();
        boolean canComplete = status == ApplicationStatus.ACCEPTED && row.isScheduleEnded() && !myDone;
        boolean showChat = !row.isBlocked() && status != ApplicationStatus.NOT_COMPLETED;
        CompanionResponse.Review review = status == ApplicationStatus.COMPLETED && row.getReviewScore() != null
                ? new CompanionResponse.Review(row.getReviewId(), row.getReviewScore(), row.getReviewComment()) : null;

        return new CompanionResponse(row.getApplicationId(), row.getPostId(), row.getPostTitle(), row.getStatus(),
                host ? "HOST" : "MATE", counterpart(row), items(items),
                row.isHostDone(), row.isMateDone(), canComplete, showChat ? row.getOpenChatUrl() : null, row.isBlocked(), review,
                row.isMyReviewed(), status == ApplicationStatus.COMPLETED && row.isReviewOpen() && !row.isMyReviewed());
    }

    // ---- D7 확정 동행 취소 ----

    @Transactional
    public ApplicationStatusResponse cancel(int memberId, int applicationId) {
        ApplicationState state = requireParticipant(memberId, applicationId);
        // 일정을 다시 여는 동안 모집글 수정(C4)·종료(C5)가 끼어들지 못하게 수락과 같은 순서로 잠근다
        lockParticipantsAndPlan(state);
        if (companionDao.cancelIfAccepted(applicationId) == 0) throw new ApiException(ErrorCode.COMPANION_NOT_ACCEPTED);
        companionDao.reopenSelectedItems(applicationId);
        companionDao.reopenPostIfAutoClosed(state.getPostId());
        return new ApplicationStatusResponse(applicationId, ApplicationStatus.CANCELED.name());
    }

    // ---- D8 동행 완료 ----

    @Transactional
    public CompleteResponse complete(int memberId, int applicationId) {
        ApplicationState state = requireParticipant(memberId, applicationId);
        if (!ApplicationStatus.ACCEPTED.name().equals(state.getStatus())) throw new ApiException(ErrorCode.COMPANION_NOT_ACCEPTED);
        if (!companionDao.isScheduleEnded(applicationId)) throw new ApiException(ErrorCode.SCHEDULE_NOT_ENDED);

        int changed = state.getHostId() == memberId ? companionDao.markHostDone(applicationId) : companionDao.markMateDone(applicationId);
        if (changed == 0) {
            // 그 사이에 상태가 바뀌었는지, 이미 눌렀는지 다시 읽어 구분한다
            boolean stillAccepted = ApplicationStatus.ACCEPTED.name().equals(requireState(applicationId).getStatus());
            throw new ApiException(stillAccepted ? ErrorCode.COMPLETE_ALREADY_PRESSED : ErrorCode.COMPANION_NOT_ACCEPTED);
        }
        // 두 사람이 모두 눌러 완료가 되면 그 자리에서 마일리지를 적립한다 (UC21)
        if (companionDao.completeIfBothDone(applicationId) == 1) {
            mileageService.earnForCompletion(applicationId, state.getHostId(), state.getApplicantId());
        }

        ApplicationState after = requireState(applicationId);
        return new CompleteResponse(applicationId, after.getStatus(), after.isHostDone(), after.isMateDone());
    }

    /** 완료 만료 (UC13). 한쪽만 눌렀거나 아무도 누르지 않았어도 같다. 바뀐 건수를 돌려준다. */
    @Transactional
    public int expireUncompleted() {
        return companionDao.expireUncompleted(COMPLETE_WINDOW_DAYS);
    }

    // ---- 공통 ----

    private ApplicationState requireState(int applicationId) {
        ApplicationState state = companionDao.findState(applicationId);
        if (state == null) throw new ApiException(ErrorCode.APPLICATION_NOT_FOUND);
        return state;
    }

    private ApplicationState requireParticipant(int memberId, int applicationId) {
        ApplicationState state = requireState(applicationId);
        if (!state.isParticipant(memberId)) throw new ApiException(ErrorCode.FORBIDDEN, "이 동행의 당사자만 할 수 있어요");
        return state;
    }

    /** 고른 일정을 여행지 현지 시각으로 바꾼다. */
    private static List<CompanionResponse.Item> items(List<ApplicationItemRow> items) {
        return items.stream().map(item -> new CompanionResponse.Item(item.getPlanItemId(), item.getPlaceName(),
                localTime(item.getStartAtUtc(), item.getTimeZone()), localTime(item.getEndAtUtc(), item.getTimeZone()),
                item.getTimeZone())).toList();
    }

    private Map<Integer, List<ApplicationItemRow>> itemsOf(List<ApplicationRow> rows) {
        if (rows.isEmpty()) return Map.of();
        List<Integer> ids = rows.stream().map(ApplicationRow::getApplicationId).toList();
        return companionDao.findItems(ids).stream().collect(Collectors.groupingBy(ApplicationItemRow::getApplicationId));
    }

    private static MemberSummaryResponse counterpart(ApplicationRow row) {
        if (Member.WITHDRAWN.equals(row.getCounterpartStatus())) return MemberSummaryResponse.withdrawnMember();
        return new MemberSummaryResponse(row.getCounterpartId(), row.getCounterpartNickname(),
                MemberMapping.profileImageUrl(row.getCounterpartProfileImageKey()), row.getCounterpartGrade(), false);
    }

    /** UTC 로 저장한 시각을 현지 시각으로 바꾼다. 예: 2026-12-14T21:00+09:00 */
    static String localTime(LocalDateTime utc, String timeZone) {
        if (utc == null) return null;
        ZoneId zone = ZoneId.of(Objects.requireNonNullElse(timeZone, "Asia/Seoul"));
        return utc.atOffset(ZoneOffset.UTC).atZoneSameInstant(zone).toOffsetDateTime().toString();
    }
}
