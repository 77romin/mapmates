package com.ssafy.mapmates.config;

import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.method.support.HandlerMethodArgumentResolver;
import org.springframework.web.servlet.config.annotation.CorsRegistry;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

import com.ssafy.mapmates.common.AuthInterceptor;
import com.ssafy.mapmates.common.LoginMemberResolver;
import com.ssafy.mapmates.service.ProfileImageService;

import lombok.RequiredArgsConstructor;

@Configuration
@RequiredArgsConstructor
public class WebConfig implements WebMvcConfigurer {
    private final AuthInterceptor authInterceptor;
    private final LoginMemberResolver loginMemberResolver;

    /** 프론트 주소는 코드에 쓰지 않고 설정값으로 둔다 (배포 주소가 달라진다). */
    @Value("${mapmates.cors.allowed-origins}")
    private String[] allowedOrigins;

    @Value("${mapmates.upload-dir}")
    private String uploadDir;

    @Override
    public void addCorsMappings(CorsRegistry registry) {
        registry.addMapping("/api/**")
                .allowedOrigins(allowedOrigins)
                .allowedMethods("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")
                .allowedHeaders("*");
    }

    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        registry.addInterceptor(authInterceptor).addPathPatterns("/api/**");
    }

    /** 올린 프로필 사진을 먼저 찾고, 없으면 함께 배포한 기본 이미지(default.png)를 준다. */
    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        String uploaded = ProfileImageService.profileDir(uploadDir).toUri().toString();
        registry.addResourceHandler("/images/profile/**")
                .addResourceLocations(uploaded.endsWith("/") ? uploaded : uploaded + "/", "classpath:/static/images/profile/");
    }

    @Override
    public void addArgumentResolvers(List<HandlerMethodArgumentResolver> resolvers) {
        resolvers.add(loginMemberResolver);
    }
}
