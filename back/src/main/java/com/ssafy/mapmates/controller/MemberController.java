package com.ssafy.mapmates.controller;

import java.util.Map;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.member.AvailableResponse;
import com.ssafy.mapmates.dto.member.MeResponse;
import com.ssafy.mapmates.dto.member.ProfileImageResponse;
import com.ssafy.mapmates.dto.member.PublicProfileResponse;
import com.ssafy.mapmates.dto.member.SignupRequest;
import com.ssafy.mapmates.dto.member.SignupResponse;
import com.ssafy.mapmates.dto.member.TravelProfileRequest;
import com.ssafy.mapmates.dto.member.TravelProfileResponse;
import com.ssafy.mapmates.dto.member.UpdateMeRequest;
import com.ssafy.mapmates.dto.member.WithdrawRequest;
import com.ssafy.mapmates.service.AuthService;
import com.ssafy.mapmates.service.MemberService;
import com.ssafy.mapmates.service.ProfileImageService;

import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class MemberController {
    private final MemberService memberService;
    private final AuthService authService;
    private final ProfileImageService profileImageService;

    /** A4 */
    @GetMapping("/me")
    public MeResponse me(@LoginMember(allowIncomplete = true) LoginUser user) {
        return memberService.getMe(user.id());
    }

    /** A5 */
    @PutMapping("/me")
    public MeResponse updateMe(@LoginMember LoginUser user, @Valid @RequestBody UpdateMeRequest req) {
        return memberService.updateMe(user.id(), req);
    }

    /** A6 */
    @DeleteMapping("/me")
    public Map<String, Boolean> withdraw(@LoginMember(allowIncomplete = true) LoginUser user, @RequestBody(required = false) WithdrawRequest req) {
        memberService.withdraw(user.id(), req);
        return Map.of("ok", true);
    }

    /** A7 */
    @PutMapping("/me/profile")
    public TravelProfileResponse saveTravelProfile(@LoginMember LoginUser user, @Valid @RequestBody TravelProfileRequest req) {
        return memberService.saveTravelProfile(user.id(), req);
    }

    /** A8 */
    @GetMapping("/{memberId}/profile")
    public PublicProfileResponse publicProfile(@LoginMember LoginUser user, @PathVariable int memberId) {
        return memberService.getPublicProfile(memberId);
    }

    /** A10. 가입 마무리 화면에서도 올릴 수 있다. */
    @PutMapping(value = "/me/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ProfileImageResponse uploadProfileImage(@LoginMember(allowIncomplete = true) LoginUser user,
            @RequestPart("image") MultipartFile image) {
        return profileImageService.upload(user.id(), image);
    }

    /** A11 */
    @DeleteMapping("/me/profile-image")
    public ProfileImageResponse deleteProfileImage(@LoginMember(allowIncomplete = true) LoginUser user) {
        return profileImageService.delete(user.id());
    }

    /** A17. 소셜 로그인으로 처음 들어온 회원이 닉네임과 약관을 채운다. */
    @PostMapping("/me/signup")
    public SignupResponse signup(@LoginMember(allowIncomplete = true) LoginUser user, @Valid @RequestBody SignupRequest req) {
        return authService.completeSignup(user.id(), req);
    }

    /** A12. 로그인한 회원이 자기 닉네임을 그대로 확인하면 쓸 수 있다고 답한다. */
    @GetMapping("/nickname/check")
    public AvailableResponse checkNickname(@LoginMember(required = false, allowIncomplete = true) LoginUser user, @RequestParam String nickname) {
        return memberService.checkNickname(nickname, user == null ? null : user.id());
    }
}
