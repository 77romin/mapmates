package com.ssafy.mapmates.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.mail.javamail.JavaMailSender;

/** SMTP 설정(spring.mail.host)이 있으면 SMTP 로 보내고, 없으면 로그에 남긴다. */
@Configuration
public class MailConfig {
    @Bean
    @ConditionalOnProperty(name = "spring.mail.host")
    MailSender smtpMailSender(JavaMailSender javaMailSender, @Value("${mapmates.mail.from:}") String from,
            @Value("${spring.mail.username:}") String username) {
        return new SmtpMailSender(javaMailSender, from.isBlank() ? username : from);
    }

    @Bean
    @ConditionalOnMissingBean(MailSender.class)
    MailSender logMailSender(@Value("${mapmates.front-url}") String frontUrl) {
        return new LogMailSender(frontUrl);
    }
}
