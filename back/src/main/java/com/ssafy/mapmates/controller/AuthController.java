package com.ssafy.mapmates.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.member.AvailableResponse;
import com.ssafy.mapmates.dto.member.EmailCheckRequest;
import com.ssafy.mapmates.dto.member.EmailCodeRequest;
import com.ssafy.mapmates.dto.member.EmailCodeSentResponse;
import com.ssafy.mapmates.dto.member.EmailVerifiedResponse;
import com.ssafy.mapmates.dto.member.JoinRequest;
import com.ssafy.mapmates.dto.member.JoinResponse;
import com.ssafy.mapmates.dto.member.LoginRequest;
import com.ssafy.mapmates.dto.member.LoginResponse;
import com.ssafy.mapmates.service.AuthService;
import com.ssafy.mapmates.service.EmailVerificationService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {
    private final AuthService authService;
    private final EmailVerificationService emailVerification;

    /** A1 */
    @PostMapping("/join")
    public JoinResponse join(@Valid @RequestBody JoinRequest req) {
        return authService.join(req);
    }

    /** A2 */
    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.login(req);
    }

    /** A3. 토큰은 서버에 저장하지 않으므로 프론트가 지우면 끝난다. */
    @PostMapping("/logout")
    public Map<String, Boolean> logout(@LoginMember(allowIncomplete = true) LoginUser user) {
        return Map.of("ok", true);
    }

    /** A16. 이메일이 주소와 서버 로그에 남지 않도록 POST 로 받는다. */
    @PostMapping("/email/check")
    public AvailableResponse checkEmail(@Valid @RequestBody EmailCheckRequest req) {
        return authService.checkEmail(req.email());
    }

    /** A18. 가입할 이메일로 인증번호를 보낸다. */
    @PostMapping("/email/code")
    public EmailCodeSentResponse sendEmailCode(@Valid @RequestBody EmailCheckRequest req) {
        return emailVerification.send(req.email());
    }

    /** A19. 메일로 받은 인증번호를 확인한다. */
    @PostMapping("/email/verify")
    public EmailVerifiedResponse verifyEmail(@Valid @RequestBody EmailCodeRequest req) {
        return emailVerification.confirm(req.email(), req.code());
    }
}
