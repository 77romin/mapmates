package com.ssafy.mapmates.service;

import java.time.Year;
import java.time.ZoneOffset;
import java.util.EnumMap;
import java.util.List;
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
import com.ssafy.mapmates.dto.member.SignupRequest;
import com.ssafy.mapmates.dto.member.SignupResponse;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class AuthService {
    private final MemberDao memberDao;
    private final JwtUtil jwtUtil;
    private final EmailVerificationService emailVerification;

    @Value("${mapmates.terms-version}")
    private String termsVersion;

    /**
     * 이메일 가입 (A1). 약관은 받은 것만 한 줄씩 남기고, 필수 약관이 빠지면 가입을 막는다.
     * 이메일은 인증(A18, A19)을 마친 것만 받는다.
     */
    @Transactional
    public JoinResponse join(JoinRequest req) {
        Map<AgreementCode, Boolean> agreements = requireAgreements(req.agreements());

        String email = normalizeEmail(req.email());
        if (memberDao.existsByEmail(email)) throw new ApiException(ErrorCode.EMAIL_DUPLICATED);
        if (memberDao.existsByNickname(req.nickname(), null)) throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);
        if (!emailVerification.allowsJoin(email)) throw new ApiException(ErrorCode.EMAIL_NOT_VERIFIED);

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
        emailVerification.consume(email);
        return new JoinResponse(member.getId(), member.getNickname());
    }

    /** 소셜 가입 마무리 (A17). 닉네임이 비어 있는 회원만 할 수 있고, 약관은 이메일 가입과 같은 규칙으로 받는다. */
    @Transactional
    public SignupResponse completeSignup(int memberId, SignupRequest req) {
        Map<AgreementCode, Boolean> agreements = requireAgreements(req.agreements());
        if (req.birthYear() != null && req.birthYear() > Year.now(ZoneOffset.UTC).getValue()) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "출생연도를 확인해 주세요");
        }
        Member member = memberDao.findById(memberId);
        if (member == null || Member.WITHDRAWN.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (Member.SUSPENDED.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        if (member.getNickname() != null) throw new ApiException(ErrorCode.SIGNUP_ALREADY_DONE);
        if (memberDao.existsByNickname(req.nickname(), memberId)) throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);

        int updated;
        try {
            updated = memberDao.completeSignupIfPending(memberId, req.nickname(),
                    req.gender() == null ? null : req.gender().name(), req.birthYear());
        } catch (DuplicateKeyException e) {
            throw new ApiException(ErrorCode.NICKNAME_DUPLICATED);
        }
        // 같은 회원이 동시에 두 번 보낸 경우 한쪽만 통과한다
        if (updated == 0) throw new ApiException(ErrorCode.SIGNUP_ALREADY_DONE);
        agreements.forEach((code, agreed) -> memberDao.insertAgreement(memberId, code.name(), agreed, termsVersion));
        return new SignupResponse(memberId, req.nickname(), member.getPace() == null);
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

    /** 받은 약관을 코드별로 모은다. 필수 약관에 동의하지 않았으면 막는다. */
    private static Map<AgreementCode, Boolean> requireAgreements(List<AgreementRequest> requests) {
        Map<AgreementCode, Boolean> agreements = new EnumMap<>(AgreementCode.class);
        for (AgreementRequest a : requests) agreements.put(a.code(), a.agreed());
        for (AgreementCode code : AgreementCode.values()) {
            if (code.required() && !Boolean.TRUE.equals(agreements.get(code))) {
                throw new ApiException(ErrorCode.REQUIRED_AGREEMENT_MISSING);
            }
        }
        return agreements;
    }

    static String normalizeEmail(String email) {
        return email.trim().toLowerCase(Locale.ROOT);
    }

    private static boolean isEmailKey(DuplicateKeyException e) {
        String message = e.getMostSpecificCause().getMessage();
        return message != null && message.contains("uq_member_email");
    }
}
