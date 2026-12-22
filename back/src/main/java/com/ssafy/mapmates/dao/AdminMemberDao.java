package com.ssafy.mapmates.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 계정 정지·해제 (H10). */
@Mapper
public interface AdminMemberDao {
    /** 관리자와 탈퇴한 회원은 바꾸지 않는다. 바뀐 행 수를 준다. */
    int updateStatus(@Param("memberId") int memberId, @Param("status") String status);

    /** 신고당한 회원. 없는 신고면 null. */
    Integer findReportedMember(@Param("reportId") int reportId);

    /** 접수 상태인 신고만 처리 완료로 바꾼다. */
    int markReportDone(@Param("reportId") int reportId, @Param("adminId") int adminId);
}
