package com.ssafy.mapmates.service;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.JwtUtil;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.common.PasswordUtil;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.AgreementCode;
import com.ssafy.mapmates.dto.member.AgreementRequest;
import com.ssafy.mapmates.dto.member.AvailableResponse;
import com.ssafy.mapmates.dto.member.JoinRequest;
import com.ssafy.mapmates.dto.member.JoinResponse;
import com.ssafy.mapmates.dto.member.LoginRequest;
import com.ssafy.mapmates.dto.member.LoginResponse;
import com.ssafy.mapmates.dto.member.Member;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final MemberDao memberDao;
    private final JwtUtil jwtUtil;

    @Value("${mapmates.terms-version}")
    private String termsVersion;

    /** 이메일 가입 (A1). 약관은 받은 것만 한 줄씩 남기고, 필수 약관이 빠지면 가입을 막는다. */
    @Transactional
    public JoinResponse join(JoinRequest req) {
        Map<AgreementCode, Boolean> agreements = new EnumMap<>(AgreementCode.class);
        for (AgreementRequest a : req.agreements()) agreements.put(a.code(), a.agreed());
        for (AgreementCode code : AgreementCode.values()) {
            if (code.required() && !Boolean.TRUE.equals(agreements.get(code))) {
                throw new ApiException(ErrorCode.REQUIRED_AGREEMENT_MISSING);
            }
        }

        String email = normalizeEmail(req.email());
        if (memberDao.existsByEmail(email)) throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
        if (memberDao.existsByNickname(req.nickname(), null)) throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);

        Member member = new Member();
        member.setEmail(email);
        member.setPasswordHash(PasswordUtil.hash(req.password()));
        member.setNickname(req.nickname());
        member.setRole("USER");
        try {
            memberDao.insert(member);
        } catch (DuplicateKeyException e) {
            // 위 확인과 저장 사이에 다른 사람이 먼저 가입한 경우. 유니크 제약이 마지막으로 막는다.
            throw new ApiException(isEmailKey(e) ? ErrorCode.EMAIL_DUPLICATED : ErrorCode.NICKNAME_DUPLICATED);
        }
        agreements.forEach((code, agreed) -> memberDao.insertAgreement(member.getId(), code.name(), agreed, termsVersion));
        return new JoinResponse(member.getId(), member.getNickname());
    }

    /** 이메일 로그인 (A2). 이메일이 없는 경우와 비밀번호가 틀린 경우를 구분해서 알려 주지 않는다. */
    @Transactional(readOnly = true)
    public LoginResponse login(LoginRequest req) {
        Member member = memberDao.findByEmail(normalizeEmail(req.email()));
        if (member == null || !PasswordUtil.matches(req.password(), member.getPasswordHash())) {
            throw new ApiException(ErrorCode.LOGIN_FAILED);
        }
        if (Member.SUSPENDED.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        if (!Member.ACTIVE.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_WITHDRAWN);

        String token = jwtUtil.create(new LoginUser(member.getId(), member.getRole()));
        return new LoginResponse(token,
                new LoginResponse.MemberSummary(member.getId(), member.getNickname(),
                        MemberMapping.profileImageUrl(member.getProfileImageKey()), member.getRole()),
                member.getNickname() == null, member.getPace() == null);
    }

    /** 이메일 중복 확인 (A16). 확인 뒤에 다른 사람이 먼저 가입할 수 있어 가입 때 다시 본다. */
    @Transactional(readOnly = true)
    public AvailableResponse checkEmail(String email) {
        return new AvailableResponse(!memberDao.existsByEmail(normalizeEmail(email)));
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isEmailKey(DuplicateKeyException e) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains("uq_member_email");
    }
}
