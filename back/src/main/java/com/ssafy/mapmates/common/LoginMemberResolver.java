package com.ssafy.mapmates.common;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.Member;

import lombok.RequiredArgsConstructor;

/** @LoginMember LoginUser 파라미터를 채운다. */
@Component
@RequiredArgsConstructor
public class LoginMemberResolver implements HandlerMethodArgumentResolver {
    private final MemberDao memberDao;

    @Override
    public boolean supportsParameter(MethodParameter parameter) {
        return parameter.hasParameterAnnotation(LoginMember.class) && parameter.getParameterType() == LoginUser.class;
    }

    @Override
    public Object resolveArgument(MethodParameter parameter, ModelAndViewContainer mav, NativeWebRequest request,
            WebDataBinderFactory binderFactory) {
        LoginMember rule = parameter.getParameterAnnotation(LoginMember.class);
        LoginUser user = (LoginUser) request.getAttribute(AuthInterceptor.ATTR, RequestAttributes.SCOPE_REQUEST);
        if (user == null) {
            if (rule.required() || rule.admin()) throw new ApiException(ErrorCode.LOGIN_REQUIRED);
            return null;
        }
        // 토큰은 만료 전까지 유효하므로, 발급한 뒤에 정지된 계정을 요청마다 걸러 낸다 (탈퇴한 계정은 각 서비스가 다룬다)
        if (Member.SUSPENDED.equals(memberDao.findAccountStatus(user.id()))) {
            if (!rule.required() && !rule.admin()) return null;
            throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        }
        if (rule.admin() && !user.isAdmin()) throw new ApiException(ErrorCode.FORBIDDEN);
        // 가입 마무리 전에 받은 토큰일 때만 DB 를 본다. 마무리한 뒤에는 같은 토큰으로 그대로 쓸 수 있다.
        if (user.signupPending() && !rule.allowIncomplete() && memberDao.isSignupIncomplete(user.id())) {
            throw new ApiException(ErrorCode.SIGNUP_INCOMPLETE);
        }
        return user;
    }
}
