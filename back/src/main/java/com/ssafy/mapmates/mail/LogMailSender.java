package com.ssafy.mapmates.mail;

import org.springframework.stereotype.Component;

import lombok.extern.slf4j.Slf4j;

/**
 * 메일을 실제로 보내지 않고 서버 로그에 남긴다. 메일 발송 설정 전 개발용이다.
 * SMTP 로 보내게 되면 SMTP 구현을 @Primary 로 두거나 이 클래스를 지운다.
 */
@Slf4j
@Component
public class LogMailSender implements MailSender {
    @Override
    public void send(String to, String subject, String text) {
        log.info("[메일 발송 대신 로그] to={} subject={}\n{}", mask(to), subject, text);
    }

    /** 로그에 주소를 다 남기지 않는다: ab***@example.com */
    static String mask(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        if (at < 0) return "***";
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }
}
