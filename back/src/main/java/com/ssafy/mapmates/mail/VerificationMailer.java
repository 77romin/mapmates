package com.ssafy.mapmates.mail;

import java.time.Duration;

/** 이메일 인증번호를 전하는 길. 테스트는 이 자리를 가짜로 바꿔 인증번호를 읽는다. */
public interface VerificationMailer {
    /** 보내지 못하면 org.springframework.mail.MailException 을 던진다. */
    void send(String email, String code, Duration validFor);
}
