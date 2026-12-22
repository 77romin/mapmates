package com.ssafy.mapmates.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MemberDao;

/** 시간이 지나야 보이는 규칙(만료, 다시 보내기 제한)을 시계를 돌려 확인한다. */
class EmailVerificationServiceTest {
    private static final String EMAIL = "trip@example.com";

    /** 테스트가 마음대로 앞으로 돌리는 시계 */
    static class MovingClock extends Clock {
        Instant now = Instant.parse("2026-12-22T00:00:00Z");

        @Override
        public Instant instant() {
            return now;
        }

        @Override
        public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        void forward(Duration d) {
            now = now.plus(d);
        }
    }

    final MovingClock clock = new MovingClock();
    final List<String> sent = new ArrayList<>();
    final EmailVerificationService service = new EmailVerificationService(mock(MemberDao.class),
            (email, code, validFor) -> sent.add(code), clock);

    String lastCode() {
        return sent.get(sent.size() - 1);
    }

    static ErrorCode codeOf(Throwable e) {
        return ((ApiException) e).code();
    }

    @Test
    void 인증번호는_5분이_지나면_쓸_수_없다() {
        service.send(EMAIL);
        clock.forward(EmailVerificationService.CODE_TTL);
        assertThatThrownBy(() -> service.confirm(EMAIL, lastCode()))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EMAIL_CODE_EXPIRED));
        assertThat(service.isVerified(EMAIL)).isFalse();
    }

    @Test
    void 다시_보내기는_60초_뒤에_되고_새_번호만_통한다() {
        service.send(EMAIL);
        String first = lastCode();
        clock.forward(Duration.ofSeconds(59));
        assertThatThrownBy(() -> service.send(EMAIL))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EMAIL_SEND_TOO_OFTEN));
        assertThat(sent).hasSize(1);

        clock.forward(Duration.ofSeconds(1));
        service.send(EMAIL);
        assertThat(sent).hasSize(2);
        if (!first.equals(lastCode())) {
            assertThatThrownBy(() -> service.confirm(EMAIL, first))
                    .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EMAIL_CODE_MISMATCH));
        }
        assertThat(service.confirm(EMAIL, lastCode()).verified()).isTrue();
    }

    @Test
    void 다섯_번_틀려_잠긴_뒤에도_새로_받으면_인증할_수_있다() {
        service.send(EMAIL);
        String wrong = lastCode().equals("000000") ? "000001" : "000000";
        for (int i = 0; i < EmailVerificationService.MAX_ATTEMPTS; i++) {
            assertThatThrownBy(() -> service.confirm(EMAIL, wrong)).isInstanceOf(ApiException.class);
        }
        assertThatThrownBy(() -> service.confirm(EMAIL, lastCode()))
                .satisfies(e -> assertThat(codeOf(e)).isEqualTo(ErrorCode.EMAIL_CODE_LOCKED));

        clock.forward(EmailVerificationService.RESEND_COOLDOWN);
        service.send(EMAIL);
        assertThat(service.confirm(EMAIL, lastCode()).verified()).isTrue();
    }

    @Test
    void 인증은_30분_동안_유효하고_가입에_쓰면_사라진다() {
        service.send(EMAIL);
        service.confirm(EMAIL, lastCode());
        // 인증번호 유효 시간(5분)이 지나도 인증한 상태는 남는다
        clock.forward(Duration.ofMinutes(29));
        service.purgeExpired();
        assertThat(service.isVerified(EMAIL)).isTrue();

        clock.forward(Duration.ofMinutes(1));
        assertThat(service.isVerified(EMAIL)).isFalse();

        service.send(EMAIL);
        service.confirm(EMAIL, lastCode());
        service.consume(EMAIL);
        assertThat(service.isVerified(EMAIL)).isFalse();
    }
}
