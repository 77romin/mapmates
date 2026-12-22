package com.ssafy.mapmates.support;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.context.annotation.Primary;
import org.springframework.mail.MailSendException;
import org.springframework.stereotype.Component;

import com.ssafy.mapmates.mail.VerificationMailer;

/** 테스트에서는 메일을 보내지 않고 인증번호를 여기에 모아 둔다. */
@Component
@Primary
public class CapturingMailer implements VerificationMailer {
    /** 이 주소로 보내면 SMTP 서버가 거절한 것처럼 실패한다. */
    public static final String FAILING_DOMAIN = "@fail.example.com";

    private final Map<String, String> codes = new ConcurrentHashMap<>();

    @Override
    public void send(String email, String code, Duration validFor) {
        if (email.endsWith(FAILING_DOMAIN)) throw new MailSendException("테스트용 발송 실패");
        codes.put(email, code);
    }

    /** 마지막으로 보낸 인증번호. 보낸 적이 없으면 null. */
    public String codeFor(String email) {
        return codes.get(email.toLowerCase());
    }
}
