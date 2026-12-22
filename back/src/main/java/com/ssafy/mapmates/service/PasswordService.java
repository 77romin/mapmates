package com.ssafy.mapmates.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PasswordResetToken;
import com.ssafy.mapmates.common.PasswordUtil;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.ChangePasswordRequest;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.mail.MailSender;

import lombok.extern.slf4j.Slf4j;

/**
 * 비밀번호 변경 (A13), 찾기 링크 보내기 (A14), 링크로 새 비밀번호 저장 (A15).
 * 찾기는 가입 여부가 드러나지 않게 항상 같은 답을 준다 (D48).
 */
@Slf4j
@Service
public class PasswordService {
    static final Duration RESEND_INTERVAL = Duration.ofMinutes(1);

    private final MemberDao memberDao;
    private final PasswordResetToken resetToken;
    private final MailSender mailSender;
    private final String frontUrl;
    private final Clock clock;
    /** 같은 이메일로는 1분에 한 번만 보낸다. 서버를 다시 켜면 비워진다. */
    private final Map<String, Instant> lastSent = new ConcurrentHashMap<>();

    @Autowired
    public PasswordService(MemberDao memberDao, PasswordResetToken resetToken, MailSender mailSender,
            @Value("${mapmates.front-url}") String frontUrl) {
        this(memberDao, resetToken, mailSender, frontUrl, Clock.systemUTC());
    }

    PasswordService(MemberDao memberDao, PasswordResetToken resetToken, MailSender mailSender, String frontUrl, Clock clock) {
        this.memberDao = memberDao;
        this.resetToken = resetToken;
        this.mailSender = mailSender;
        this.frontUrl = frontUrl.replaceAll("/+$", "");
        this.clock = clock;
    }

    /** A13. 비밀번호가 있으면 지금 비밀번호를 확인한다. 소셜 가입자는 지금 비밀번호 없이 처음 정한다. */
    @Transactional
    public void change(int memberId, ChangePasswordRequest req) {
        Member m = memberDao.findById(memberId);
        if (m == null || !Member.ACTIVE.equals(m.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (m.getPasswordHash() != null && !PasswordUtil.matches(req.currentPassword(), m.getPasswordHash())) {
            throw new ApiException(ErrorCode.PASSWORD_MISMATCH);
        }
        memberDao.updatePasswordHashIfActive(memberId, PasswordUtil.hash(req.newPassword()));
    }

    /**
     * A14. 비밀번호가 있는 회원에게는 새 비밀번호를 정하는 링크를, 소셜 가입자에게는 가입한 방법으로 로그인하라는 안내를 보낸다.
     * 없는 이메일, 탈퇴·정지 회원, 1분 안에 다시 누른 경우에도 아무 일 없이 같은 답을 준다.
     */
    @Transactional(readOnly = true)
    public void requestReset(String rawEmail) {
        String email = AuthService.normalizeEmail(rawEmail);
        Instant now = clock.instant();
        if (lastSent.size() > 10_000) lastSent.values().removeIf(t -> t.plus(RESEND_INTERVAL).isBefore(now));
        Instant prev = lastSent.get(email);
        if (prev != null && prev.plus(RESEND_INTERVAL).isAfter(now)) return;

        Member m = memberDao.findByEmail(email);
        if (m == null || !Member.ACTIVE.equals(m.getAccountStatus())) return;
        lastSent.put(email, now);

        if (m.getPasswordHash() != null) {
            String link = frontUrl + "/password/reset#token=" + resetToken.create(m.getId(), m.getPasswordHash());
            mailSender.send(email, "[너랑 갈.지도] 비밀번호 다시 정하기", """
                    %s님, 아래 링크에서 새 비밀번호를 정해 주세요. 링크는 %d분 동안 한 번만 쓸 수 있어요.
                    %s

                    직접 요청하지 않았다면 이 메일은 무시해 주세요. 비밀번호는 바뀌지 않아요.
                    """.formatted(m.getNickname(), PasswordResetToken.TTL.toMinutes(), link));
        } else {
            List<String> providers = memberDao.findSocialProviders(m.getId());
            mailSender.send(email, "[너랑 갈.지도] 로그인 방법 안내", """
                    %s님은 %s 계정으로 가입했어요. 비밀번호 없이 그 계정으로 로그인해 주세요.
                    로그인한 뒤 마이페이지에서 비밀번호를 따로 정할 수도 있어요.
                    """.formatted(m.getNickname(), providers.isEmpty() ? "소셜" : String.join("·", providers.stream().map(PasswordService::providerName).toList())));
        }
    }

    /** A15. 링크의 토큰이 만료됐거나, 이미 썼거나(비밀번호가 바뀜), 잘못됐으면 401 RESET_TOKEN_INVALID. */
    @Transactional
    public void reset(String token, String newPassword) {
        Integer memberId = resetToken.memberId(token);
        Member m = memberId == null ? null : memberDao.findById(memberId);
        if (m == null || !Member.ACTIVE.equals(m.getAccountStatus()) || !resetToken.verify(token, m.getPasswordHash())) {
            throw new ApiException(ErrorCode.RESET_TOKEN_INVALID);
        }
        // 같은 링크를 동시에 두 번 눌러도 한 번만 바뀌도록, 읽은 해시 그대로일 때만 바꾼다
        int updated = memberDao.updatePasswordHashIfUnchanged(memberId, m.getPasswordHash(), PasswordUtil.hash(newPassword));
        if (updated == 0) throw new ApiException(ErrorCode.RESET_TOKEN_INVALID);
        lastSent.remove(m.getEmail());
    }

    private static String providerName(String code) {
        return switch (code) {
            case "GOOGLE" -> "구글";
            case "KAKAO" -> "카카오";
            default -> code;
        };
    }
}
