package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.application.ApplyTarget;
import com.ssafy.mapmates.dto.application.MateApplication;
import com.ssafy.mapmates.dto.mate.ApplicationItemRow;
import com.ssafy.mapmates.dto.mate.SelectedCost;
import com.ssafy.mapmates.dto.mate.ApplicationRow;

/** 동행 요청 보내기·취소·보낸 요청 (D1~D3). SQL 은 resources/mapper/MateApplicationMapper.xml 에 있다. */
@Mapper
public interface MateApplicationDao {
    /** 모집글 상태와 공개 일정. 공개 일정이 없으면 planItemId 가 null 인 한 줄. 모집글이 없으면 빈 목록. */
    Integer lockPlanOfPost(@Param("postId") int postId);

    List<ApplyTarget> findTarget(@Param("postId") int postId);

    String findMemberStatus(@Param("memberId") int memberId);

    String findMemberGender(@Param("memberId") int memberId);

    /** 고른 일정의 비용 합계 (통화, 아는 비용 합, 모르는 일정 수). */
    SelectedCost sumItemsCost(@Param("itemIds") Collection<Integer> itemIds);

    boolean existsBlockBetween(@Param("a") int a, @Param("b") int b);

    boolean existsActive(@Param("postId") int postId, @Param("memberId") int memberId);

    /** 내 검색에서 나온 이 모집글의 추천 결과인지. */
    boolean isMyMatchResult(@Param("resultId") int resultId, @Param("memberId") int memberId, @Param("postId") int postId);

    /** 넣은 뒤 새 ID 를 돌려준다. 같은 모집글에 진행 중 요청이 있으면 UNIQUE 로 막힌다. */
    int insert(MateApplication app);

    int insertItems(@Param("applicationId") int applicationId, @Param("itemIds") Collection<Integer> itemIds);

    int markApplied(@Param("resultId") int resultId);

    List<ApplicationRow> findSent(@Param("memberId") int memberId, @Param("status") String status,
            @Param("size") int size, @Param("offset") int offset);

    long countSent(@Param("memberId") int memberId, @Param("status") String status);

    List<ApplicationItemRow> findItems(@Param("applicationIds") Collection<Integer> applicationIds);

    /** 요청한 회원. 없으면 null. */
    Integer findApplicantId(@Param("id") int id);

    /** PENDING 일 때만 CANCELED 로 바꾼다. */
    int cancelIfPending(@Param("id") int id);


    /** 고른 일정 가운데 하나라도 시작한 대기 요청을 만료한다 (D30). 바꾼 줄 수를 돌려준다. */
    int expireStartedPending();
}
