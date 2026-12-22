package com.ssafy.mapmates.mail;

/**
 * 메일 보내기. 비밀번호 찾기(A14)가 쓴다.
 * 지금은 SMTP 라이브러리가 없어 LogMailSender 가 기본이다. spring-boot-starter-mail 을 넣으면 SMTP 구현으로 바꾼다.
 */
public interface MailSender {
    void send(String to, String subject, String text);
}
