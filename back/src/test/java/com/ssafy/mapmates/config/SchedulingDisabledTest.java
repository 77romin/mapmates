package com.ssafy.mapmates.config;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.ApplicationContext;
import org.springframework.scheduling.annotation.ScheduledAnnotationBeanPostProcessor;
import org.springframework.test.context.ActiveProfiles;

import com.ssafy.mapmates.batch.AdminBatchJob;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
class SchedulingDisabledTest {
    @Autowired
    ApplicationContext context;

    @Test
    void 테스트에서는_배치가_정해진_시각에_돌지_않는다() {
        assertThat(context.getBeansOfType(SchedulingConfig.class)).isEmpty();
        assertThat(context.getBeansOfType(ScheduledAnnotationBeanPostProcessor.class)).isEmpty();
        // 배치 자체는 그대로 있어서 직접 부르거나 관리자 화면에서 돌릴 수 있다
        assertThat(context.getBeansOfType(AdminBatchJob.class)).isNotEmpty();
    }
}
