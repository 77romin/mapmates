package com.ssafy.mapmates.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.member.ChangePasswordRequest;
import com.ssafy.mapmates.dto.member.PasswordResetConfirmRequest;
import com.ssafy.mapmates.dto.member.PasswordResetRequest;
import com.ssafy.mapmates.service.PasswordService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

/** 비밀번호 변경과 찾기. 변경은 로그인한 회원, 찾기는 누구나. */
@RestController
@RequiredArgsConstructor
public class PasswordController {
    private final PasswordService passwordService;

    /** A13 */
    @PutMapping("/api/members/me/password")
    public Map<String, Boolean> change(@LoginMember LoginUser user, @Valid @RequestBody ChangePasswordRequest req) {
        passwordService.change(user.id(), req);
        return Map.of("changed", true);
    }

    /** A14. 가입 여부와 상관없이 항상 { sent: true } 다. */
    @PostMapping("/api/auth/password/reset-request")
    public Map<String, Boolean> requestReset(@Valid @RequestBody PasswordResetRequest req) {
        passwordService.requestReset(req.email());
        return Map.of("sent", true);
    }

    /** A15 */
    @PostMapping("/api/auth/password/reset")
    public Map<String, Boolean> reset(@Valid @RequestBody PasswordResetConfirmRequest req) {
        passwordService.reset(req.token(), req.newPassword());
        return Map.of("reset", true);
    }
}
