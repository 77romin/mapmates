package com.ssafy.mapmates.mail;

import java.time.Duration;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * 인증번호를 SMTP 로 보낸다. spring.mail.host 가 비어 있으면 메일을 보내지 않는다.
 * 그때 프론트 주소가 localhost 면(로컬 개발) 인증번호를 서버 로그에 남기고, 그 밖의 서버에서는 보내기 실패로 답한다.
 * 서버 로그에 인증번호가 남으면 로그를 볼 수 있는 사람이 남의 이메일로 가입할 수 있어서다. 배포 서버에서는 SMTP 값을 채운다.
 */
@Slf4j
@Component
public class SmtpVerificationMailer implements VerificationMailer {
    private final JavaMailSender sender;
    private final String from;
    private final boolean local;

    public SmtpVerificationMailer(ObjectProvider<JavaMailSender> sender, @Value("${spring.mail.host:}") String host,
            @Value("${mapmates.mail.from:}") String from, @Value("${spring.mail.username:}") String username,
            @Value("${mapmates.front-url}") String frontUrl) {
        // host 를 빈 값으로 적어 둔 경우에도 스프링은 발송기를 만들기 때문에 값까지 본다
        this.sender = host.isBlank() ? null : sender.getIfAvailable();
        this.from = from.isBlank() ? username : from;
        this.local = LogMailSender.isLocal(frontUrl);
        if (this.sender == null) {
            log.warn(local ? "spring.mail.host 가 비어 있어요. 인증 메일을 보내지 않고 인증번호를 로그에 남겨요"
                    : "spring.mail.host 가 비어 있어요. 인증 메일을 보낼 수 없어 이메일 가입이 막혀요");
        }
    }

    @Override
    public void send(String email, String code, Duration validFor) {
        if (sender == null) {
            if (!local) throw new MailSendException("SMTP 설정이 없어요");
            log.info("[메일 미설정] {} 의 인증번호: {}", email, code);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        if (!from.isBlank()) message.setFrom(from);
        message.setTo(email);
        message.setSubject("[너랑 갈.지도] 이메일 인증번호 " + code);
        message.setText("""
                안녕하세요, 너랑 갈.지도예요.

                회원가입 화면에 아래 인증번호를 입력해 주세요.

                    %s

                인증번호는 %d분 동안 쓸 수 있어요.
                가입을 요청한 적이 없다면 이 메일은 무시하셔도 돼요.
                """.formatted(code, validFor.toMinutes()));
        sender.send(message);
    }
}
