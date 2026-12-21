package com.ssafy.mapmates.common;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 컨트롤러 파라미터(LoginUser)에 붙이면 JWT 의 로그인 회원을 넣어 준다.
 * 로그인하지 않았으면 401 LOGIN_REQUIRED. required = false 면 null 을 넣는다 (누구나 볼 수 있는 조회).
 * admin = true 면 ADMIN 이 아닐 때 403 FORBIDDEN.
 * 소셜 가입을 마무리하지 않은 회원은 403 SIGNUP_INCOMPLETE 로 막는다. allowIncomplete = true 인 곳만 쓸 수 있다.
 */
@Target(ElementType.PARAMETER)
@Retention(RetentionPolicy.RUNTIME)
public @interface LoginMember {
    boolean required() default true;

    boolean admin() default false;

    boolean allowIncomplete() default false;
}
