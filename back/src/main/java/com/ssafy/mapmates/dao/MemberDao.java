package com.ssafy.mapmates.dao;

import java.time.LocalTime;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.member.Member;

@Mapper
public interface MemberDao {
    Member findById(@Param("id") int id);

    Member findByEmail(@Param("email") String email);

    boolean existsByEmail(@Param("email") String email);

    /** excludeId 가 있으면 그 회원은 빼고 본다 (내 닉네임 그대로 저장). */
    boolean existsByNickname(@Param("nickname") String nickname, @Param("excludeId") Integer excludeId);

    int insert(Member member);

    int insertAgreement(@Param("memberId") int memberId, @Param("code") String code,
            @Param("agreed") boolean agreed, @Param("termsVersion") String termsVersion);

    List<String> findSocialProviders(@Param("memberId") int memberId);

    int updateBasicIfActive(@Param("id") int id, @Param("nickname") String nickname, @Param("aboutMe") String aboutMe);

    int updateTravelProfileIfActive(@Param("id") int id, @Param("gender") String gender,
            @Param("birthYear") Integer birthYear, @Param("pace") int pace, @Param("interests") String interestsJson,
            @Param("preferredStartTime") LocalTime preferredStartTime, @Param("smoking") Boolean smoking);

    /** 모집자이거나 요청자인 요청 가운데 주어진 상태의 수. */
    int countApplicationsByStatus(@Param("memberId") int memberId, @Param("status") String status);

    /** ACTIVE 일 때만 탈퇴 처리한다. 바뀐 행 수를 준다. */
    int withdrawIfActive(@Param("id") int id);

    int deleteSocialAccounts(@Param("memberId") int memberId);

    int closeOpenPostsOf(@Param("memberId") int memberId);
}
