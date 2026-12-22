package com.ssafy.mapmates.mail;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import lombok.extern.slf4j.Slf4j;

/** SMTP 로 보낸다. 실패하면 로그만 남긴다. 본문(찾기 링크)은 로그에 남기지 않는다. */
@Slf4j
public class SmtpMailSender implements MailSender {
    private final JavaMailSender javaMailSender;
    private final String from;

    public SmtpMailSender(JavaMailSender javaMailSender, String from) {
        this.javaMailSender = javaMailSender;
        this.from = from;
    }

    @Override
    public void send(String to, String subject, String text) {
        SimpleMailMessage message = new SimpleMailMessage();
        if (from != null && !from.isBlank()) message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(text);
        try {
            javaMailSender.send(message);
        } catch (MailException e) {
            log.warn("메일을 보내지 못했어요 to={} subject={} reason={}", LogMailSender.mask(to), subject, e.getMessage());
        }
    }
}
