package com.ssafy.mapmates.mail;

/**
 * 메일 보내기. 비밀번호 찾기(A14)가 쓴다.
 * spring.mail.host 가 있으면 SmtpMailSender, 없으면 LogMailSender 가 쓰인다 (MailConfig).
 * 보내지 못해도 예외를 던지지 않는다. 호출한 쪽의 답이 달라지면 가입 여부가 드러나기 때문이다.
 */
public interface MailSender {
    void send(String to, String subject, String text);
}
