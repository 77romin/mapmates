package com.ssafy.mapmates.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.JwtUtil;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.SocialLoginResult;
import com.ssafy.mapmates.oauth.OAuthClient;
import com.ssafy.mapmates.oauth.OAuthUser;
import com.ssafy.mapmates.oauth.SocialProvider;

import lombok.RequiredArgsConstructor;

@Service
@RequiredArgsConstructor
public class SocialLoginService {
    private final OAuthClient oauthClient;
    private final MemberDao memberDao;
    private final JwtUtil jwtUtil;

    /**
     * 콜백의 code 로 로그인한다 (A9-1). 처음 보는 소셜 계정이면 닉네임이 없는 회원을 만들고,
     * 그 회원은 가입 마무리(A17) 전까지 다른 기능을 쓰지 못한다.
     */
    @Transactional
    public SocialLoginResult login(SocialProvider provider, String code) {
        OAuthUser user = oauthClient.fetchUser(provider, code);
        Member member = memberDao.findBySocial(provider.name(), user.providerUserId());
        if (member == null) member = register(provider, user);

        if (Member.SUSPENDED.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        if (!Member.ACTIVE.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_WITHDRAWN);

        boolean needsProfile = member.getNickname() == null;
        String token = jwtUtil.create(new LoginUser(member.getId(), member.getRole(), needsProfile));
        return new SocialLoginResult(token, needsProfile, member.getPace() == null);
    }

    private Member register(SocialProvider provider, OAuthUser user) {
        // 구글이 확인해 준 이메일만 로그인 이메일로 둔다. 카카오 가입자는 이메일 없이 만든다 (ERD).
        String email = provider == SocialProvider.GOOGLE && user.emailVerified() && user.email() != null
                ? AuthService.normalizeEmail(user.email()) : null;
        // 같은 이메일로 이미 가입한 회원에 자동으로 붙이지 않는다.
        // 가입 때 이메일 소유를 확인하지 않아서, 남이 먼저 만든 계정에 소셜 로그인이 연결될 수 있기 때문이다.
        if (email != null && memberDao.existsByEmail(email)) throw new ApiException(ErrorCode.EMAIL_DUPLICATED);

        Member member = new Member();
        member.setEmail(email);
        member.setRole("USER");
        try {
            memberDao.insert(member);
            memberDao.insertSocialAccount(member.getId(), provider.name(), user.providerUserId(), user.email());
        } catch (DuplicateKeyException e) {
            // 같은 계정으로 동시에 두 번 들어온 경우. 다시 시도하면 먼저 만든 회원으로 로그인된다.
            throw new ApiException(ErrorCode.OAUTH_FAILED);
        }
        member.setAccountStatus(Member.ACTIVE);
        return member;
    }
}
