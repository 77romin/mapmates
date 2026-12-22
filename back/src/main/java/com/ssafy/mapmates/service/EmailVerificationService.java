package com.ssafy.mapmates.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.MailException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.EmailCodeSentResponse;
import com.ssafy.mapmates.dto.member.EmailVerifiedResponse;
import com.ssafy.mapmates.mail.VerificationMailer;

import lombok.extern.slf4j.Slf4j;

/**
 * 가입 전 이메일 인증 (A18, A19). 인증번호를 메일로 보내고, 맞게 입력한 이메일만 가입(A1)을 통과시킨다.
 * 인증번호와 인증 상태는 서버 메모리에 둔다. 서버를 다시 띄우면 사라지고, 그때는 다시 인증하면 된다.
 * 서버를 여러 대로 늘리면 이 저장소를 DB 나 Redis 로 옮겨야 한다.
 */
@Slf4j
@Service
public class EmailVerificationService {
    public static final Duration CODE_TTL = Duration.ofMinutes(5);
    public static final Duration RESEND_COOLDOWN = Duration.ofSeconds(60);
    /** 인증한 뒤 가입을 마칠 때까지 주는 시간 */
    public static final Duration VERIFIED_TTL = Duration.ofMinutes(30);
    public static final int MAX_ATTEMPTS = 5;

    /** verifiedUntil 이 있으면 인증을 마친 이메일이다. */
    private record Entry(String code, Instant sentAt, Instant expiresAt, int attempts, Instant verifiedUntil) {
        Instant keepUntil() {
            return verifiedUntil != null ? verifiedUntil : expiresAt;
        }
    }

    private final Map<String, Entry> entries = new ConcurrentHashMap<>();
    private final SecureRandom random = new SecureRandom();
    private final MemberDao memberDao;
    private final VerificationMailer mailer;
    private final Clock clock;
    private final boolean required;

    @Autowired
    public EmailVerificationService(MemberDao memberDao, VerificationMailer mailer,
            @Value("${mapmates.email-verification.required:true}") boolean required) {
        this(memberDao, mailer, Clock.systemUTC(), required);
    }

    EmailVerificationService(MemberDao memberDao, VerificationMailer mailer, Clock clock) {
        this(memberDao, mailer, clock, true);
    }

    private EmailVerificationService(MemberDao memberDao, VerificationMailer mailer, Clock clock, boolean required) {
        this.memberDao = memberDao;
        this.mailer = mailer;
        this.clock = clock;
        this.required = required;
    }

    /** 인증 메일 보내기 (A18). 같은 이메일로는 60초에 한 번만 보낸다. */
    public EmailCodeSentResponse send(String rawEmail) {
        String email = AuthService.normalizeEmail(rawEmail);
        if (memberDao.existsByEmail(email)) throw new ApiException(ErrorCode.EMAIL_DUPLICATED);

        Instant now = clock.instant();
        String code = "%06d".formatted(random.nextInt(1_000_000));
        Entry created = new Entry(code, now, now.plus(CODE_TTL), 0, null);
        // 동시에 두 번 눌러도 한 통만 나가도록 먼저 자리를 잡고 보낸다
        Entry stored = entries.compute(email, (key, old) -> old != null && now.isBefore(old.sentAt().plus(RESEND_COOLDOWN)) ? old : created);
        if (stored != created) {
            long wait = Math.max(1, Duration.between(now, stored.sentAt().plus(RESEND_COOLDOWN)).toSeconds());
            throw new ApiException(ErrorCode.EMAIL_SEND_TOO_OFTEN, wait + "초 뒤에 다시 보낼 수 있어요", Map.of("retryAfterSeconds", wait));
        }
        try {
            mailer.send(email, code, CODE_TTL);
        } catch (MailException e) {
            // 보내지 못했으면 기다리지 않고 바로 다시 시도할 수 있게 한다
            entries.remove(email, created);
            log.warn("인증 메일을 보내지 못했어요: {}", e.getMessage());
            throw new ApiException(ErrorCode.EMAIL_SEND_FAILED);
        }
        return new EmailCodeSentResponse(CODE_TTL.toSeconds(), RESEND_COOLDOWN.toSeconds());
    }

    /** 인증번호 확인 (A19). 5번 틀리면 그 인증번호는 버리고 새로 받게 한다. */
    public EmailVerifiedResponse confirm(String rawEmail, String code) {
        String email = AuthService.normalizeEmail(rawEmail);
        Instant now = clock.instant();
        ErrorCode[] failure = new ErrorCode[1];
        entries.compute(email, (key, old) -> {
            if (old == null || !now.isBefore(old.keepUntil())) {
                failure[0] = ErrorCode.EMAIL_CODE_EXPIRED;
                return null;
            }
            boolean matches = MessageDigest.isEqual(old.code().getBytes(StandardCharsets.UTF_8), code.getBytes(StandardCharsets.UTF_8));
            if (old.verifiedUntil() != null) {
                // 이미 인증한 이메일에 같은 번호를 다시 보낸 경우는 그대로 통과시킨다
                if (!matches) failure[0] = ErrorCode.EMAIL_CODE_MISMATCH;
                return old;
            }
            if (old.attempts() >= MAX_ATTEMPTS) {
                failure[0] = ErrorCode.EMAIL_CODE_LOCKED;
                return old;
            }
            if (!matches) {
                failure[0] = old.attempts() + 1 >= MAX_ATTEMPTS ? ErrorCode.EMAIL_CODE_LOCKED : ErrorCode.EMAIL_CODE_MISMATCH;
                return new Entry(old.code(), old.sentAt(), old.expiresAt(), old.attempts() + 1, null);
            }
            return new Entry(old.code(), old.sentAt(), old.expiresAt(), old.attempts(), now.plus(VERIFIED_TTL));
        });
        if (failure[0] != null) throw new ApiException(failure[0]);
        return new EmailVerifiedResponse(true, VERIFIED_TTL.toSeconds());
    }

    /**
     * 가입(A1)이 묻는다. 이 이메일로 가입해도 되는지.
     * mapmates.email-verification.required=false 면 인증 없이도 된다. 테스트 설정만 이렇게 둔다.
     */
    public boolean allowsJoin(String normalizedEmail) {
        return !required || isVerified(normalizedEmail);
    }

    /** 인증을 마쳤고 아직 유효한 이메일인지. */
    public boolean isVerified(String normalizedEmail) {
        Entry entry = entries.get(normalizedEmail);
        return entry != null && entry.verifiedUntil() != null && clock.instant().isBefore(entry.verifiedUntil());
    }

    /** 가입에 쓴 인증은 지운다. 한 번 인증으로 한 번만 가입한다. */
    public void consume(String normalizedEmail) {
        entries.remove(normalizedEmail);
    }

    /** 쓰지 않고 지난 인증번호를 10분마다 치운다. */
    @Scheduled(fixedDelay = 600_000)
    public void purgeExpired() {
        Instant now = clock.instant();
        // 다시 보내기 제한 시간이 유효 시간보다 짧아서 유효 시간만 보면 된다
        entries.values().removeIf(entry -> !now.isBefore(entry.keepUntil()));
    }
}
