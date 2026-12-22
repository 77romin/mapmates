package com.ssafy.mapmates.service;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.time.Instant;
import java.util.regex.Pattern;

import javax.imageio.ImageIO;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.ProfileImageResponse;

import lombok.extern.slf4j.Slf4j;

/** 프로필 사진 (A10, A11). 파일은 upload-dir/profile 에 두고 DB 에는 파일 이름만 둔다. */
@Service
@Slf4j
public class ProfileImageService {
    public static final long MAX_BYTES = 5L * 1024 * 1024;
    /** 서버가 지은 이름만 지운다. DB 값이 잘못돼도 다른 경로의 파일을 건드리지 않는다. */
    private static final Pattern OWN_FILE = Pattern.compile("\\d+_\\d+\\.(png|jpg)");
    private static final byte[] PNG = { (byte) 0x89, 'P', 'N', 'G', 0x0D, 0x0A, 0x1A, 0x0A };
    private static final byte[] JPG = { (byte) 0xFF, (byte) 0xD8, (byte) 0xFF };

    private final MemberDao memberDao;
    private final Path dir;

    public ProfileImageService(MemberDao memberDao, @Value("${mapmates.upload-dir}") String uploadDir) {
        this.memberDao = memberDao;
        this.dir = profileDir(uploadDir);
    }

    public static Path profileDir(String uploadDir) {
        return Path.of(uploadDir).toAbsolutePath().normalize().resolve("profile");
    }

    /** 사진 올리기 (A10). 확장자나 Content-Type 을 믿지 않고 파일 내용으로 JPG·PNG 인지 본다. */
    @Transactional
    public ProfileImageResponse upload(int memberId, MultipartFile image) {
        if (image == null || image.isEmpty()) throw new ApiException(ErrorCode.INVALID_IMAGE);
        if (image.getSize() > MAX_BYTES) throw new ApiException(ErrorCode.IMAGE_TOO_LARGE);
        byte[] bytes;
        try {
            bytes = image.getBytes();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        String ext = startsWith(bytes, PNG) ? "png" : startsWith(bytes, JPG) ? "jpg" : null;
        if (ext == null || !decodable(bytes)) throw new ApiException(ErrorCode.INVALID_IMAGE);

        Member member = requireActive(memberId);
        String key = memberId + "_" + Instant.now().getEpochSecond() + "." + ext;
        try {
            Files.createDirectories(dir);
            Path temp = Files.createTempFile(dir, "upload", ".tmp");
            Files.write(temp, bytes);
            Files.move(temp, dir.resolve(key), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        memberDao.updateProfileImageIfActive(memberId, key);
        if (!key.equals(member.getProfileImageKey())) deleteFile(member.getProfileImageKey());
        return new ProfileImageResponse(MemberMapping.profileImageUrl(key));
    }

    /** 사진 지우기 (A11). 사진이 없어도 성공으로 답한다. */
    @Transactional
    public ProfileImageResponse delete(int memberId) {
        Member member = requireActive(memberId);
        memberDao.updateProfileImageIfActive(memberId, null);
        deleteFile(member.getProfileImageKey());
        return new ProfileImageResponse(MemberMapping.profileImageUrl(null));
    }

    private Member requireActive(int memberId) {
        Member m = memberDao.findById(memberId);
        if (m == null || Member.WITHDRAWN.equals(m.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (Member.SUSPENDED.equals(m.getAccountStatus())) throw new ApiException(ErrorCode.ACCOUNT_SUSPENDED);
        return m;
    }

    /** 지금 트랜잭션이 커밋된 뒤에 파일을 지운다. 되돌려지면 파일은 남는다. 트랜잭션 밖이면 바로 지운다. */
    public void deleteFileAfterCommit(String key) {
        if (key == null) return;
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            deleteFile(key);
            return;
        }
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override
            public void afterCommit() {
                deleteFile(key);
            }
        });
    }

    private void deleteFile(String key) {
        if (key == null || !OWN_FILE.matcher(key).matches()) return;
        try {
            Files.deleteIfExists(dir.resolve(key));
        } catch (IOException e) {
            log.warn("이전 프로필 사진을 지우지 못했다: {}", key);
        }
    }

    private static boolean startsWith(byte[] bytes, byte[] prefix) {
        if (bytes.length < prefix.length) return false;
        for (int i = 0; i < prefix.length; i++) {
            if (bytes[i] != prefix[i]) return false;
        }
        return true;
    }

    private static boolean decodable(byte[] bytes) {
        try {
            return ImageIO.read(new ByteArrayInputStream(bytes)) != null;
        } catch (IOException | RuntimeException e) {
            return false;
        }
    }
}
