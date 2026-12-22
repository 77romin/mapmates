package com.ssafy.mapmates.mail;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;

import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSenderImpl;

class MailSenderTest {

    @Test
    void 로컬일_때만_찾기_링크를_그대로_로그에_남긴다() {
        assertThat(LogMailSender.isLocal("http://localhost:5173")).isTrue();
        assertThat(LogMailSender.isLocal("http://127.0.0.1:5173/")).isTrue();
        assertThat(LogMailSender.isLocal("https://withyoumap.site")).isFalse();
        assertThat(LogMailSender.isLocal("https://localhost.evil.com")).isFalse();
        assertThat(LogMailSender.mask("abcdef@example.com")).isEqualTo("ab***@example.com");
    }

    @Test
    void SMTP_발송이_실패해도_예외를_던지지_않는다() {
        List<SimpleMailMessage> sent = new ArrayList<>();
        JavaMailSenderImpl failing = new JavaMailSenderImpl() {
            @Override
            public void send(SimpleMailMessage... messages) {
                sent.addAll(List.of(messages));
                throw new MailSendException("smtp down");
            }
        };
        SmtpMailSender sender = new SmtpMailSender(failing, "noreply@withyoumap.site");
        assertThatCode(() -> sender.send("a@example.com", "제목", "본문")).doesNotThrowAnyException();
        assertThat(sent).hasSize(1);
        assertThat(sent.get(0).getFrom()).isEqualTo("noreply@withyoumap.site");
        assertThat(sent.get(0).getTo()).containsExactly("a@example.com");
    }
}
