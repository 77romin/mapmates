package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.mate.ApplicationItemRow;
import com.ssafy.mapmates.dto.mate.ApplicationRow;
import com.ssafy.mapmates.dto.mate.ApplicationState;
import com.ssafy.mapmates.dto.mate.SelectedCost;

/** 받은 요청, 수락·거절, 확정 동행 (D4~D8). 상태를 바꾸는 UPDATE 는 조건을 달고 바뀐 행 수를 돌려준다. */
@Mapper
public interface CompanionDao {
    // ---- 조회 ----
    List<ApplicationRow> findReceived(@Param("hostId") int hostId, @Param("status") String status,
            @Param("postId") Integer postId, @Param("size") int size, @Param("offset") int offset);

    long countReceived(@Param("hostId") int hostId, @Param("status") String status, @Param("postId") Integer postId);

    List<ApplicationRow> findCompanions(@Param("memberId") int memberId, @Param("status") String status,
            @Param("size") int size, @Param("offset") int offset);

    long countCompanions(@Param("memberId") int memberId, @Param("status") String status);

    List<ApplicationItemRow> findItems(@Param("applicationIds") List<Integer> applicationIds);

    ApplicationState findState(@Param("id") int id);

    // ---- 수락 때 다시 보는 조건 ----
    /**
     * 모집글의 일정 행을 잠근다. 같은 모집글에서 겹치는 일(일정 수정, 모집글 수정·종료·삭제, 요청)이 끝날 때까지 기다린다.
     * 회원 행(MemberDao.lockForUpdate)을 잠근 뒤에 부른다. PlanDao.lockPlan 이 생기면 그것으로 바꾼다.
     */
    Integer lockPlan(@Param("planId") int planId);

    /** 고른 일정 가운데 이미 시작한 것의 수. */
    int countStartedItems(@Param("id") int id);

    /** 이 요청이 고른 일정을 하나라도 같이 고른, 같은 모집글의 다른 대기 요청을 EXPIRED 로 바꾼다. 바뀐 건수를 준다. */
    int expirePendingOnSameItems(@Param("id") int id, @Param("postId") int postId);

    boolean existsBlockBetween(@Param("a") int a, @Param("b") int b);

    SelectedCost sumSelectedCost(@Param("id") int id);

    /** 이 요청의 일정과 시간이 겹치는, 두 사람의 다른 확정 동행 일정 수. */
    int countScheduleConflicts(@Param("id") int id, @Param("hostId") int hostId, @Param("applicantId") int applicantId);

    int countSelectedItems(@Param("id") int id);

    // ---- 상태 변경 ----
    int acceptIfPending(@Param("id") int id);

    int rejectIfPending(@Param("id") int id);

    /** 고른 일정 가운데 아직 열려 있는 것을 닫는다. 바뀐 수가 고른 수보다 적으면 이미 찬 일정이 있다. */
    int closeSelectedItems(@Param("id") int id);

    int reopenSelectedItems(@Param("id") int id);

    /** 열린 일정이 하나도 없으면 모집글을 닫는다 (D45). */
    int closePostIfFull(@Param("postId") int postId);

    /** 자동으로 닫혔고 마감이 지나지 않은 모집글만 다시 연다 (D58). */
    int reopenPostIfAutoClosed(@Param("postId") int postId);

    int cancelIfAccepted(@Param("id") int id);

    boolean isScheduleEnded(@Param("id") int id);

    int markHostDone(@Param("id") int id);

    int markMateDone(@Param("id") int id);

    int completeIfBothDone(@Param("id") int id);

    /** 일정이 끝나고 days 일이 지나도록 완료되지 않은 확정 동행을 NOT_COMPLETED 로 바꾼다. */
    int expireUncompleted(@Param("days") int days);
}
