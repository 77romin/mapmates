package com.ssafy.mapmates.common;

import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;

/**
 * Authorization: Bearer 토큰을 읽어 요청에 로그인 회원을 담아 둔다.
 * 로그인이 필요한지는 여기서 정하지 않는다. 컨트롤러 파라미터의 @LoginMember 가 정한다.
 */
@Component
@RequiredArgsConstructor
public class AuthInterceptor implements HandlerInterceptor {
    static final String ATTR = "loginUser";
    private static final String PREFIX = "Bearer ";
    private final JwtUtil jwtUtil;

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse res, Object handler) {
        String auth = req.getHeader("Authorization");
        if (auth != null && auth.startsWith(PREFIX)) {
            LoginUser user = jwtUtil.parse(auth.substring(PREFIX.length()));
            if (user != null) req.setAttribute(ATTR, user);
        }
        return true;
    }
}
