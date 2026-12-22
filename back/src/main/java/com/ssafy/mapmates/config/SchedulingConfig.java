package com.ssafy.mapmates.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * 배치(@Scheduled)를 정해진 시각에 돌린다. mapmates.scheduling.enabled=false 면 끈다.
 * 테스트(application-test.properties)는 꺼 둔다. 테스트가 만든 데이터를 배치가 도중에 바꾸지 않게 하려는 것이다.
 * 꺼도 배치를 직접 부르거나 관리자 화면(H5)에서 돌리는 것은 그대로 된다.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "mapmates.scheduling.enabled", havingValue = "true", matchIfMissing = true)
public class SchedulingConfig {
}
