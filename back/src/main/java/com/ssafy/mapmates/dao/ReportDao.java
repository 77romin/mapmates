package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.report.AdminReportRow;
import com.ssafy.mapmates.dto.report.Report;

@Mapper
public interface ReportDao {
    int insert(Report report);

    /** 같은 신고자가 같은 대상에 낸, 아직 처리되지 않은 신고가 있는지. */
    boolean existsUnhandledSame(Report report);

    /** 이 회원이 받았고, 공개됐고, 숨겨지지 않은 평가인가. */
    boolean isReviewShownTo(@Param("reviewId") int reviewId, @Param("memberId") int memberId);

    /** 평가를 쓴 회원. 없는 평가면 null. */
    Integer findReviewWriter(@Param("reviewId") int reviewId);

    /** 댓글을 쓴 회원. 없거나 지워진 댓글이면 null. */
    Integer findCommentWriter(@Param("commentId") int commentId);

    /** 두 회원이 이 요청의 모집자와 요청자인가. */
    boolean isApplicationBetween(@Param("applicationId") int applicationId, @Param("a") int a, @Param("b") int b);

    List<AdminReportRow> findForAdmin(@Param("status") String status, @Param("size") int size, @Param("offset") int offset);

    long countForAdmin(@Param("status") String status);

    AdminReportRow findOneForAdmin(@Param("id") int id);

    int updateStatus(@Param("id") int id, @Param("status") String status, @Param("adminId") int adminId,
            @Param("memo") String memo);
}
