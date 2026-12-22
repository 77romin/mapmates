package com.ssafy.mapmates.service;

import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.MateApplicationDao;
import com.ssafy.mapmates.dto.application.ApplyRequest;
import com.ssafy.mapmates.dto.application.ApplyResponse;
import com.ssafy.mapmates.dto.application.ApplyTarget;
import com.ssafy.mapmates.dto.application.MateApplication;
import com.ssafy.mapmates.dto.application.SentApplicationResponse;
import com.ssafy.mapmates.dto.mate.ApplicationItemRow;
import com.ssafy.mapmates.dto.mate.SelectedCost;
import com.ssafy.mapmates.dto.mate.ApplicationRow;
import com.ssafy.mapmates.dto.mate.ApplicationStatus;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

import lombok.RequiredArgsConstructor;

/**
 * 동행 요청 보내기(D1)·보낸 요청(D2)·취소(D3).
 * 수락·거절과 그 뒤 진행(D4~D8)은 CompanionService 가 맡는다.
 */
@Service
@RequiredArgsConstructor
public class MateApplicationService {
    private final MateApplicationDao applicationDao;
    private final MemberService memberService;

    /** D1 고른 일정으로 동행 요청 */
    @Transactional
    public ApplyResponse apply(int memberId, int postId, ApplyRequest req) {
        // 일정 줄을 먼저 잠가, 같은 일정이 수정(B4)되는 동안에는 요청이 기다리게 한다.
        // 잠근 뒤에 읽어야 방금 바뀐 항목 시각·공개 여부를 본다.
        applicationDao.lockPlanOfPost(postId);
        List<ApplyTarget> rows = applicationDao.findTarget(postId);
        if (rows.isEmpty()) throw new ApiException(ErrorCode.POST_NOT_FOUND);
        ApplyTarget post = rows.get(0);
        if (post.getHostId() == memberId) throw new ApiException(ErrorCode.FORBIDDEN, "내 모집글에는 요청할 수 없어요");
        // 정지·탈퇴한 모집자의 글은 목록·상세에서 안 보이므로 요청도 없는 글로 본다
        if (!Member.ACTIVE.equals(post.getHostAccountStatus())) throw new ApiException(ErrorCode.POST_NOT_FOUND);
        if (!Member.ACTIVE.equals(applicationDao.findMemberStatus(memberId))) throw new ApiException(ErrorCode.FORBIDDEN);
        // 모집글 올리기(C3)와 같은 기준: 여행 성향이 있어야 요청할 수 있다
        if (memberService.getMe(memberId).travelProfile() == null) throw new ApiException(ErrorCode.TRAVEL_PROFILE_REQUIRED);
        if (applicationDao.existsBlockBetween(memberId, post.getHostId())) throw new ApiException(ErrorCode.BLOCKED_RELATION);

        LocalDateTime now = LocalDateTime.now(ZoneOffset.UTC);
        boolean deadlinePassed = post.getDeadlineAtUtc() != null && !post.getDeadlineAtUtc().isAfter(now);
        if (!MatePostService.OPEN.equals(post.getPostStatus()) || deadlinePassed) throw new ApiException(ErrorCode.POST_CLOSED);

        // 고른 일정은 이 모집글의 공개 일정이어야 하고, 아직 비어 있고(is_open), 시작 전이어야 한다
        Map<Integer, ApplyTarget> items = new HashMap<>();
        rows.stream().filter(r -> r.getPlanItemId() != null).forEach(r -> items.put(r.getPlanItemId(), r));
        Set<Integer> picked = new LinkedHashSet<>(req.planItemIds());
        for (Integer id : picked) {
            ApplyTarget it = items.get(id);
            if (it == null) throw new ApiException(ErrorCode.POST_ITEM_INVALID, "모집글에 공개된 일정만 고를 수 있어요");
            if (!it.isItemOpen()) throw new ApiException(ErrorCode.SLOT_FULL);
            if (it.getStartAtUtc() == null || !it.getStartAtUtc().isAfter(now)) throw new ApiException(ErrorCode.POST_ITEM_PAST);
        }

        checkPostConditions(memberId, post, picked);

        if (applicationDao.existsActive(postId, memberId)) throw new ApiException(ErrorCode.APPLICATION_DUPLICATED);
        if (req.matchResultId() != null && !applicationDao.isMyMatchResult(req.matchResultId(), memberId, postId)) {
            throw new ApiException(ErrorCode.FORBIDDEN, "내 추천 결과가 아니에요");
        }

        MateApplication app = new MateApplication();
        app.setPostId(postId);
        app.setMemberId(memberId);
        app.setMatchResultId(req.matchResultId());
        app.setMessage(req.message() == null || req.message().isBlank() ? null : req.message().trim());
        try {
            applicationDao.insert(app);
        } catch (DuplicateKeyException e) {
            // 두 번 눌러 동시에 들어온 경우 (진행 중 요청 UNIQUE)
            throw new ApiException(ErrorCode.APPLICATION_DUPLICATED);
        }
        applicationDao.insertItems(app.getId(), picked);
        if (req.matchResultId() != null) applicationDao.markApplied(req.matchResultId());
        return new ApplyResponse(app.getId(), ApplicationStatus.PENDING.name());
    }

    /**
     * 모집글의 필수 조건(선호 성별, 최대 예산)을 요청 때도 본다.
     * D4 수락(CompanionService.checkPostConditions)과 같은 기준이라, 수락할 수 없는 요청은 처음부터 들어오지 않는다.
     */
    private void checkPostConditions(int memberId, ApplyTarget post, Set<Integer> picked) {
        if (post.getPreferredGender() != null && !post.getPreferredGender().equals(applicationDao.findMemberGender(memberId))) {
            throw new ApiException(ErrorCode.HARD_CONDITION_MISMATCH);
        }
        if (post.getMaxBudgetKrw() == null) return;
        SelectedCost cost = applicationDao.sumItemsCost(picked);
        // 원화가 아닌 일정은 환산 기준이 없어 예산을 비교하지 않는다 (D4 와 같음)
        if (cost == null || !"KRW".equals(cost.getCurrency())) return;
        if (cost.getUnknownCount() > 0 || cost.getTotalCost() > post.getMaxBudgetKrw()) {
            throw new ApiException(ErrorCode.HARD_CONDITION_MISMATCH);
        }
    }

    /** D2 보낸 요청 */
    @Transactional(readOnly = true)
    public PageResponse<SentApplicationResponse> sent(int memberId, String status, Integer page, Integer size) {
        if (status != null && ApplicationStatus.parse(status) == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "status 값이 올바르지 않아요");
        }
        String code = status == null ? null : ApplicationStatus.parse(status).name();
        Paging paging = Paging.of(page, size);
        List<ApplicationRow> rows = applicationDao.findSent(memberId, code, paging.size(), paging.offset());

        Map<Integer, List<Integer>> items = new HashMap<>();
        if (!rows.isEmpty()) {
            for (ApplicationItemRow it : applicationDao.findItems(rows.stream().map(ApplicationRow::getApplicationId).toList())) {
                items.computeIfAbsent(it.getApplicationId(), k -> new ArrayList<>()).add(it.getPlanItemId());
            }
        }
        List<SentApplicationResponse> result = rows.stream().map(row -> new SentApplicationResponse(
                row.getApplicationId(), row.getPostId(), row.getPostTitle(), row.getStatus(),
                items.getOrDefault(row.getApplicationId(), List.of()), PlanService.utcText(row.getCreatedAtUtc()),
                host(row), row.getMatchResultId() == null ? null
                        : new SentApplicationResponse.Match(row.getScoreFinal(), row.getMatchResultId())))
                .toList();
        return PageResponse.of(result, paging, applicationDao.countSent(memberId, code));
    }

    /** D3 수락 전 요청 취소 */
    @Transactional
    public ApplyResponse cancel(int memberId, int applicationId) {
        Integer applicant = applicationDao.findApplicantId(applicationId);
        if (applicant == null) throw new ApiException(ErrorCode.APPLICATION_NOT_FOUND);
        if (applicant != memberId) throw new ApiException(ErrorCode.FORBIDDEN, "내가 보낸 요청만 취소할 수 있어요");
        if (applicationDao.cancelIfPending(applicationId) == 0) throw new ApiException(ErrorCode.APPLICATION_NOT_PENDING);
        return new ApplyResponse(applicationId, ApplicationStatus.CANCELED.name());
    }

    private static MemberSummaryResponse host(ApplicationRow row) {
        if (Member.WITHDRAWN.equals(row.getCounterpartStatus())) return MemberSummaryResponse.withdrawnMember();
        return new MemberSummaryResponse(row.getCounterpartId(), row.getCounterpartNickname(),
                MemberMapping.profileImageUrl(row.getCounterpartProfileImageKey()), row.getCounterpartGrade(), false);
    }

    /** 대기 요청 만료 (D30). 고른 일정이 시작하면 PENDING → EXPIRED. 배치가 부른다. */
    @Transactional
    public int expireStartedPending() {
        return applicationDao.expireStartedPending();
    }
}
