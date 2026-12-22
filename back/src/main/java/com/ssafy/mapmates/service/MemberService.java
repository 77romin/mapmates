package com.ssafy.mapmates.service;

import java.time.Year;
import java.time.ZoneOffset;
import java.util.Map;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.AvailableResponse;
import com.ssafy.mapmates.dto.member.JoinRequest;
import com.ssafy.mapmates.dto.member.MeResponse;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.PublicProfileResponse;
import com.ssafy.mapmates.dto.member.TravelProfileRequest;
import com.ssafy.mapmates.dto.member.TravelProfileResponse;
import com.ssafy.mapmates.dto.member.UpdateMeRequest;
import com.ssafy.mapmates.dto.member.WithdrawRequest;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class MemberService {
    private static final String WITHDRAW_CONFIRM_TEXT = "탈퇴";
    /** 평가가 이 수보다 적으면 평점을 공개하지 않는다 (D03). */
    private static final int MIN_REVIEWS_FOR_SCORE = 5;

    private final MemberDao memberDao;
    private final ProfileImageService profileImageService;

    /** 내 정보 (A4). */
    @Transactional(readOnly = true)
    public MeResponse getMe(int memberId) {
        Member m = requireActive(memberId);
        return new MeResponse(m.getId(), m.getEmail(), m.getNickname(),
                MemberMapping.profileImageUrl(m.getProfileImageKey()), m.getAboutMe(), m.getRole(),
                memberDao.findSocialProviders(memberId), m.getPasswordHash() != null,
                MemberMapping.travelProfile(m), m.getNickname() == null, m.getPace() == null,
                m.getGrade(), m.getReviewCount(), m.getTotalMileage(), m.getGender(), m.getBirthYear());
    }

    /** 닉네임·자기소개 수정 (A5). */
    @Transactional
    public MeResponse updateMe(int memberId, UpdateMeRequest req) {
        requireActive(memberId);
        if (memberDao.existsByNickname(req.nickname(), memberId)) throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);
        String aboutMe = req.aboutMe() == null || req.aboutMe().isBlank() ? null : req.aboutMe().strip();
        try {
            memberDao.updateBasicIfActive(memberId, req.nickname(), aboutMe);
        } catch (DuplicateKeyException e) {
            throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);
        }
        return getMe(memberId);
    }

    /**
     * 탈퇴 (A6, D33). 행은 남기고 개인정보만 비운다.
     * 확정 동행이나 대기 요청이 남아 있으면 상대가 있는 약속이라 막는다.
     */
    @Transactional
    public void withdraw(int memberId, WithdrawRequest req) {
        if (req == null || !WITHDRAW_CONFIRM_TEXT.equals(req.confirmText())) {
            throw new ApiException(ErrorCode.CONFIRM_TEXT_MISMATCH);
        }
        String profileImageKey = requireActive(memberId).getProfileImageKey();
        int accepted = memberDao.countApplicationsByStatus(memberId, "ACCEPTED");
        int pending = memberDao.countApplicationsByStatus(memberId, "PENDING");
        if (accepted > 0 || pending > 0) {
            throw new ApiException(ErrorCode.WITHDRAW_BLOCKED, ErrorCode.WITHDRAW_BLOCKED.message(),
                    Map.of("acceptedCount", accepted, "pendingCount", pending));
        }
        if (memberDao.withdrawIfActive(memberId) == 0) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        memberDao.deleteSocialAccounts(memberId);
        memberDao.closeOpenPostsOf(memberId);
        // 올린 프로필 사진도 개인정보라 파일까지 지운다. 탈퇴가 확정된 뒤에 지운다
        profileImageService.deleteFileAfterCommit(profileImageKey);
    }

    /** 나의 여행 성향 저장 (A7). 성별·출생연도도 여기서 받는다 (D42). */
    @Transactional
    public TravelProfileResponse saveTravelProfile(int memberId, TravelProfileRequest req) {
        if (req.birthYear() != null && req.birthYear() > Year.now(ZoneOffset.UTC).getValue()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "출생연도를 확인해 주세요");
        }
        String gender = req.gender() == null ? null : req.gender().name();
        int updated = memberDao.updateTravelProfileIfActive(memberId, gender, req.birthYear(), req.pace(),
                MemberMapping.toInterestsJson(req.interests()), req.preferredStartTime(), req.smoking());
        if (updated == 0) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        return MemberMapping.travelProfile(requireActive(memberId));
    }

    /** 여행자 공개 프로필 (A8). */
    @Transactional(readOnly = true)
    public PublicProfileResponse getPublicProfile(int memberId) {
        Member m = memberDao.findById(memberId);
        if (m == null || Member.WITHDRAWN.equals(m.getAccountStatus()) || m.getNickname() == null) {
            throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        }
        boolean scoreOpen = m.getReviewCount() >= MIN_REVIEWS_FOR_SCORE;
        return new PublicProfileResponse(m.getId(), m.getNickname(),
                MemberMapping.profileImageUrl(m.getProfileImageKey()), m.getAboutMe(), m.getPace(),
                MemberMapping.parseInterests(m.getInterests()), m.getSmoking(), m.getGrade(), m.getReviewCount(),
                scoreOpen ? m.getAdjustedScore() : null, memberDao.countApplicationsByStatus(memberId, "COMPLETED"));
    }

    /** 닉네임 중복 확인 (A12). */
    @Transactional(readOnly = true)
    public AvailableResponse checkNickname(String nickname, Integer memberId) {
        if (nickname == null || !nickname.matches(JoinRequest.NICKNAME_PATTERN)) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "닉네임은 2~12자, 한글·영문·숫자로 써 주세요");
        }
        return new AvailableResponse(!memberDao.existsByNickname(nickname, memberId));
    }

    private Member requireActive(int memberId) {
        Member m = memberDao.findById(memberId);
        if (m == null || Member.WITHDRAWN.equals(m.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (Member.SUSPENDED.equals(m.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        return m;
    }
}
