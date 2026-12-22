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

    /** 소셜 계정으로 회원을 찾는다 (A9-1). */
    Member findBySocial(@Param("provider") String provider, @Param("providerUserId") String providerUserId);

    int insertSocialAccount(@Param("memberId") int memberId, @Param("provider") String provider,
            @Param("providerUserId") String providerUserId, @Param("email") String email);

    /** 닉네임이 아직 없는 ACTIVE 회원인지. 소셜 가입 마무리 전 상태다. */
    boolean isSignupIncomplete(@Param("id") int id);

    /** 닉네임이 비어 있을 때만 채운다 (A17). 바뀐 행 수를 준다. */
    int completeSignupIfPending(@Param("id") int id, @Param("nickname") String nickname,
            @Param("gender") String gender, @Param("birthYear") Integer birthYear);

    int updateProfileImageIfActive(@Param("id") int id, @Param("key") String key);

    /** 비밀번호 변경 (A13). 활동 중인 회원만 바꾼다. */
    int updatePasswordHashIfActive(@Param("id") int id, @Param("passwordHash") String passwordHash);

    /** 비밀번호 다시 정하기 (A15). 읽은 해시 그대로일 때만 바꿔 같은 링크를 두 번 쓰지 못하게 한다. */
    int updatePasswordHashIfUnchanged(@Param("id") int id, @Param("oldHash") String oldHash, @Param("passwordHash") String passwordHash);
}
