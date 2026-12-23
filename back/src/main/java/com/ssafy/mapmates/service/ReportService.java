package com.ssafy.mapmates.service;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dao.ReportDao;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;
import com.ssafy.mapmates.dto.report.AdminReportResponse;
import com.ssafy.mapmates.dto.report.AdminReportRow;
import com.ssafy.mapmates.dto.report.HandleReportRequest;
import com.ssafy.mapmates.dto.report.HandleReportResponse;
import com.ssafy.mapmates.dto.report.Report;
import com.ssafy.mapmates.dto.report.ReportRequest;
import com.ssafy.mapmates.dto.report.ReportResponse;
import com.ssafy.mapmates.dto.report.ReportStatus;
import com.ssafy.mapmates.dto.report.ReportTargetType;

import lombok.RequiredArgsConstructor;

/** 신고 접수(G1)와 관리자 처리(H1, H2). */
@Service
@RequiredArgsConstructor
public class ReportService {
    private static final String ADMIN_TIME_ZONE = "Asia/Seoul";

    private final ReportDao reportDao;
    private final MemberDao memberDao;

    // ---- G1 ----

    @Transactional
    public ReportResponse report(int reporterId, ReportRequest req) {
        if (req.reportedId() == reporterId) throw new ApiException(ErrorCode.REPORT_SELF);
        if (memberDao.findById(req.reportedId()) == null) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);

        Report report = new Report();
        report.setReporterId(reporterId);
        report.setReportedId(req.reportedId());
        report.setTargetType(req.targetType().name());
        report.setReason(req.reason().name());
        report.setDetail(req.detail() == null || req.detail().isBlank() ? null : req.detail().strip());

        // 신고 대상이 실제로 있고, 신고당한 회원이 쓴 것인지 확인한다. 종류와 맞지 않는 ID 는 저장하지 않는다.
        if (req.targetType() == ReportTargetType.REVIEW) {
            report.setReviewId(requireWrittenBy(req.reviewId(), "reviewId", reportDao::findReviewWriter, req.reportedId()));
            // 평가는 받은 사람에게만 보인다. 남이 받은 평가나 아직 공개되지 않은 평가는 신고할 수 없다
            if (!reportDao.isReviewShownTo(req.reviewId(), reporterId)) throw new ApiException(ErrorCode.REPORT_TARGET_NOT_FOUND);
        } else if (req.targetType() == ReportTargetType.COMMENT) {
            report.setCommentId(requireWrittenBy(req.commentId(), "commentId", reportDao::findCommentWriter, req.reportedId()));
        }
        if (req.applicationId() != null) {
            if (!reportDao.isApplicationBetween(req.applicationId(), reporterId, req.reportedId())) {
                throw new ApiException(ErrorCode.REPORT_TARGET_NOT_FOUND);
            }
            report.setApplicationId(req.applicationId());
        }

        // 같은 대상을 거듭 신고해 누적 신고 수를 부풀리지 못하게 한다. 처리가 끝난 뒤에는 다시 신고할 수 있다.
        // 관련 동행(applicationId)이 다르면 다른 일로 보고 따로 받는다
        if (reportDao.existsUnhandledSame(report)) throw new ApiException(ErrorCode.REPORT_DUPLICATED);
        reportDao.insert(report);
        return new ReportResponse(report.getId(), ReportStatus.RECEIVED.name());
    }

    private Integer requireWrittenBy(Integer targetId, String field, java.util.function.Function<Integer, Integer> findWriter,
            int reportedId) {
        if (targetId == null) throw new ApiException(ErrorCode.INVALID_REQUEST, field + " 를 넣어 주세요");
        Integer writer = findWriter.apply(targetId);
        if (writer == null || writer != reportedId) throw new ApiException(ErrorCode.REPORT_TARGET_NOT_FOUND);
        return targetId;
    }

    // ---- H1 ----

    @Transactional(readOnly = true)
    public PageResponse<AdminReportResponse> getReports(String status, Integer page, Integer size) {
        if (status != null && !isStatus(status)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "status 는 RECEIVED, DONE 중 하나예요");
        }
        Paging paging = Paging.of(page, size);
        List<AdminReportResponse> items = reportDao.findForAdmin(status, paging.size(), paging.offset()).stream()
                .map(ReportService::toResponse).toList();
        return PageResponse.of(items, paging, reportDao.countForAdmin(status));
    }

    private static boolean isStatus(String value) {
        for (ReportStatus status : ReportStatus.values()) {
            if (status.name().equals(value)) return true;
        }
        return false;
    }

    private static AdminReportResponse toResponse(AdminReportRow row) {
        return new AdminReportResponse(row.getId(), row.getTargetType(), row.getReason(), row.getDetail(), row.getStatus(),
                CompanionService.localTime(row.getCreatedAtUtc(), ADMIN_TIME_ZONE),
                new AdminReportResponse.Reporter(row.getReporterId(), nickname(row.getReporterNickname())),
                new AdminReportResponse.Reported(row.getReportedId(), nickname(row.getReportedNickname()),
                        row.getReportedAccountStatus(), row.getReportedReportCount()),
                row.getApplicationId(), row.getReviewId(), row.getCommentId(), row.getCommentContent(), row.getAdminMemo(),
                row.getHandledBy(), CompanionService.localTime(row.getHandledAtUtc(), ADMIN_TIME_ZONE));
    }

    /** 탈퇴하면 닉네임이 지워진다. 관리자 화면에서는 회원 ID 를 그대로 보여 주고 이름만 바꿔 준다. */
    private static String nickname(String nickname) {
        return nickname == null ? MemberSummaryResponse.WITHDRAWN_NICKNAME : nickname;
    }

    // ---- H2 ----

    @Transactional
    public HandleReportResponse handle(int adminId, int reportId, HandleReportRequest req) {
        String memo = req.memo() == null ? null : req.memo().strip();
        if (reportDao.updateStatus(reportId, req.status().name(), adminId, memo) == 0) {
            throw new ApiException(ErrorCode.REPORT_NOT_FOUND);
        }
        AdminReportRow after = reportDao.findOneForAdmin(reportId);
        return new HandleReportResponse(reportId, after.getStatus(), after.getAdminMemo());
    }
}
