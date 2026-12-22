package com.ssafy.mapmates.service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.CompanionDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dao.ReviewDao;
import com.ssafy.mapmates.dto.mate.ApplicationState;
import com.ssafy.mapmates.dto.mate.ApplicationStatus;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;
import com.ssafy.mapmates.dto.review.AdminReviewResponse;
import com.ssafy.mapmates.dto.review.AdminReviewRow;
import com.ssafy.mapmates.dto.review.Review;
import com.ssafy.mapmates.dto.review.ReviewRequest;
import com.ssafy.mapmates.dto.review.ReviewResponse;
import com.ssafy.mapmates.dto.review.ReviewStatus;
import com.ssafy.mapmates.dto.review.ReviewStatusResponse;
import com.ssafy.mapmates.dto.review.ReviewTotals;

import lombok.RequiredArgsConstructor;

/**
 * 동행 평가 (F1), 평가 공개 (UC20), 관리자 평가 관리 (H6, H7).
 * 평가는 두 사람이 모두 쓰면 바로, 아니면 완료하고 7일 뒤에 공개된다. 공개된 평가만 평점과 등급에 들어간다.
 */
@Service
@RequiredArgsConstructor
public class ReviewService {
    /** 완료하고 이 날수 안에만 평가할 수 있고, 이 날수가 지나면 한쪽만 쓴 평가도 공개된다. */
    public static final int REVIEW_WINDOW_DAYS = 7;

    private final ReviewDao reviewDao;
    private final CompanionDao companionDao;
    private final MemberDao memberDao;

    @Transactional
    public ReviewResponse create(int memberId, int applicationId, ReviewRequest req) {
        if (reviewDao.lockApplication(applicationId) == null) throw new ApiException(ErrorCode.APPLICATION_NOT_FOUND);
        ApplicationState state = companionDao.findState(applicationId);
        if (!state.isParticipant(memberId)) throw new ApiException(ErrorCode.FORBIDDEN, "이 동행의 당사자만 할 수 있어요");
        if (!ApplicationStatus.COMPLETED.name().equals(state.getStatus())) throw new ApiException(ErrorCode.REVIEW_NOT_ALLOWED);
        if (!reviewDao.isWithinWindow(applicationId, REVIEW_WINDOW_DAYS)) throw new ApiException(ErrorCode.REVIEW_PERIOD_OVER);
        // 평가 줄을 건드리기 전에 두 사람을 먼저 잡는다. 잠금 순서는 늘 동행 -> 회원(id 작은 순) -> 평가
        memberDao.lockForUpdate(List.of(state.getHostId(), state.getApplicantId()));

        Review review = new Review();
        review.setApplicationId(applicationId);
        review.setReviewerId(memberId);
        review.setRevieweeId(state.getHostId() == memberId ? state.getApplicantId() : state.getHostId());
        review.setPromiseScore(req.promise());
        review.setMannerScore(req.manner());
        review.setCommScore(req.communication());
        review.setEngagementScore(req.participation());
        review.setAgainScore(req.rejoin());
        review.setScore(GradePolicy.score(req.promise(), req.manner(), req.communication(), req.participation(), req.rejoin()));
        String comment = req.comment() == null ? null : req.comment().strip();
        review.setComment(comment == null || comment.isEmpty() ? null : comment);
        try {
            reviewDao.insert(review);
        } catch (DuplicateKeyException e) {
            throw new ApiException(ErrorCode.REVIEW_ALREADY_WRITTEN);
        }

        boolean published = reviewDao.countByApplication(applicationId) >= 2;
        if (published) {
            reviewDao.publishByApplication(applicationId);
            refreshStats(state.getHostId());
            refreshStats(state.getApplicantId());
        }
        return new ReviewResponse(review.getId(), applicationId, review.getScore(), published);
    }

    /** 평가 공개 배치 (UC20). 여러 번 돌아도 결과가 같다. 공개한 건수를 돌려준다. */
    @Transactional
    public int publishDue() {
        // 두 쿼리가 같은 기준 시각을 써야 공개한 평가의 평점을 빠짐없이 다시 계산한다
        LocalDateTime cutoff = LocalDateTime.now(ZoneOffset.UTC).minusDays(REVIEW_WINDOW_DAYS);
        List<Integer> reviewees = reviewDao.findDueReviewees(cutoff);
        if (reviewees.isEmpty()) return 0;
        // 평가 줄을 바꾸기 전에 회원 줄부터 잡는다 (create 와 같은 순서: 회원 -> 평가)
        memberDao.lockForUpdate(reviewees);
        int published = reviewDao.publishDue(cutoff);
        reviewees.forEach(this::refreshStats);
        return published;
    }

    /** 공개되고 숨겨지지 않은 평가로 회원의 평가 수, 평점, 보정 점수, 등급을 다시 계산한다. */
    void refreshStats(int memberId) {
        // 같은 사람의 평가가 다른 동행에서 동시에 공개되면 서로 덮어쓴다. 회원 줄을 잡고, 합계는 잠금 읽기로 최신 값을 센다
        memberDao.lockForUpdate(List.of(memberId));
        ReviewTotals totals = reviewDao.totalsOf(memberId);
        BigDecimal adjusted = GradePolicy.adjusted(totals.getCount(), totals.getSum());
        reviewDao.updateMemberStats(memberId, totals.getCount(), GradePolicy.average(totals.getCount(), totals.getSum()),
                adjusted, GradePolicy.grade(totals.getCount(), adjusted));
    }

    // ---- 관리자 ----

    @Transactional(readOnly = true)
    public PageResponse<AdminReviewResponse> getForAdmin(boolean flagged, Integer page, Integer size) {
        Paging paging = Paging.of(page, size);
        List<AdminReviewResponse> items = reviewDao.findForAdmin(flagged, paging.size(), paging.offset()).stream()
                .map(ReviewService::toAdmin).toList();
        return PageResponse.of(items, paging, reviewDao.countForAdmin(flagged));
    }

    /** 숨긴 평가는 평점과 등급에서 빠진다 (H7). */
    @Transactional
    public ReviewStatusResponse changeStatus(int reviewId, ReviewStatus status) {
        AdminReviewRow row = reviewDao.findOneForAdmin(reviewId);
        if (row == null) throw new ApiException(ErrorCode.REVIEW_NOT_FOUND);
        // 다른 곳과 같은 순서로 회원 줄을 먼저 잡고 평가 줄을 바꾼다
        memberDao.lockForUpdate(List.of(row.getRevieweeId()));
        reviewDao.updateStatus(reviewId, status.name());
        refreshStats(row.getRevieweeId());
        return new ReviewStatusResponse(reviewId, status.name());
    }

    private static AdminReviewResponse toAdmin(AdminReviewRow row) {
        return new AdminReviewResponse(row.getReviewId(), row.getApplicationId(),
                new AdminReviewResponse.Writer(row.getReviewerId(), nickname(row.getReviewerNickname())),
                new AdminReviewResponse.Writer(row.getRevieweeId(), nickname(row.getRevieweeNickname())),
                row.getScore(),
                new AdminReviewResponse.Scores(row.getPromiseScore(), row.getMannerScore(), row.getCommScore(),
                        row.getEngagementScore(), row.getAgainScore()),
                row.getComment(), row.getStatus(), row.getPublishedAtUtc() != null, row.getReportCount(),
                CompanionService.localTime(row.getCreatedAtUtc(), MileageService.KST));
    }

    static String nickname(String nickname) {
        return nickname == null ? MemberSummaryResponse.WITHDRAWN_NICKNAME : nickname;
    }
}
