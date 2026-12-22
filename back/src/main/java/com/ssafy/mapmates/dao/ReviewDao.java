package com.ssafy.mapmates.dao;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.review.AdminReviewRow;
import com.ssafy.mapmates.dto.review.Review;
import com.ssafy.mapmates.dto.review.ReviewTotals;

/** 동행 평가 (F1, H6, H7) 와 평가 공개 (UC20). */
@Mapper
public interface ReviewDao {
    /** 두 사람이 동시에 평가해도 한쪽이 끝난 뒤에 진행되게 요청 행을 잠근다. 없는 요청이면 null. */
    Integer lockApplication(@Param("applicationId") int applicationId);

    /** 완료하고 days 일이 지나지 않았는가. */
    boolean isWithinWindow(@Param("applicationId") int applicationId, @Param("days") int days);

    int insert(Review review);

    int countByApplication(@Param("applicationId") int applicationId);

    int publishByApplication(@Param("applicationId") int applicationId);

    /** 완료하고 days 일이 지났는데 아직 공개되지 않은 평가를 받은 회원들. */
    List<Integer> findDueReviewees(@Param("cutoff") LocalDateTime cutoff);

    int publishDue(@Param("cutoff") LocalDateTime cutoff);

    ReviewTotals totalsOf(@Param("memberId") int memberId);

    int updateMemberStats(@Param("memberId") int memberId, @Param("count") int count, @Param("avg") BigDecimal avg,
            @Param("adjusted") BigDecimal adjusted, @Param("grade") String grade);

    List<AdminReviewRow> findForAdmin(@Param("flagged") boolean flagged, @Param("size") int size, @Param("offset") int offset);

    long countForAdmin(@Param("flagged") boolean flagged);

    AdminReviewRow findOneForAdmin(@Param("id") int id);

    int updateStatus(@Param("id") int id, @Param("status") String status);
}
