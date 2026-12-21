package com.ssafy.mapmates.common;

import org.springframework.core.MethodParameter;
import org.springframework.stereotype.Component;
import org.springframework.web.bind.support.WebDataBinderFactory;
import org.springframework.web.context.request.NativeWebRequest;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.method.support.ModelAndViewContainer;

/** @LoginMember LoginUser 파라미터를 채운다. */
@Component
public class LoginMemberResolver implements HandlerMethodArgumentResolver {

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
        if (rule.admin() && !user.isAdmin()) throw new ApiException(ErrorCode.FORBIDDEN);
        return user;
    }
}
