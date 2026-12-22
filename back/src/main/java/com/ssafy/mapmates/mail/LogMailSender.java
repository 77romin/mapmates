package com.ssafy.mapmates.mail;

import java.util.regex.Pattern;

import lombok.extern.slf4j.Slf4j;

/**
 * 메일을 보내지 않고 서버 로그에 남긴다. SMTP 설정이 없을 때만 쓰인다 (MailConfig).
 * 프론트 주소가 localhost 일 때만 찾기 링크를 그대로 남긴다. 그 밖의 서버에서는 토큰을 가려서,
 * 로그를 볼 수 있는 사람이 남의 비밀번호를 바꾸지 못하게 한다.
 */
@Slf4j
public class LogMailSender implements MailSender {
    private static final Pattern TOKEN = Pattern.compile("(token=)[^\\s&]+");
    private final boolean local;

    public LogMailSender(String frontUrl) {
        this.local = isLocal(frontUrl);
    }

    static boolean isLocal(String frontUrl) {
        return frontUrl != null && frontUrl.matches("^https?://(localhost|127\\.0\\.0\\.1)(:\\d+)?(/.*)?$");
    }

    @Override
    public void send(String to, String subject, String text) {
        String body = local ? text : TOKEN.matcher(text).replaceAll("$1***");
        log.info("[메일 발송 대신 로그] to={} subject={}\n{}", mask(to), subject, body);
    }

    /** 로그에 주소를 다 남기지 않는다: ab***@example.com */
    static String mask(String email) {
        int at = email == null ? -1 : email.indexOf('@');
        if (at < 0) return "***";
        return email.substring(0, Math.min(2, at)) + "***" + email.substring(at);
    }
}
