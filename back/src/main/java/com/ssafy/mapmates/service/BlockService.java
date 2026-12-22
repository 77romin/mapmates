package com.ssafy.mapmates.service;

import java.util.List;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.BlockDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.BlockResponse;
import com.ssafy.mapmates.dto.member.BlockedMemberResponse;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.member.MemberSummaryResponse;

import lombok.RequiredArgsConstructor;

/** 차단, 차단 해제, 차단 목록 (G2~G4). 차단하면 두 사람 사이의 대기 요청은 만료된다. 이미 확정된 동행은 그대로 남고, 동행 목록에서 blocked 로 표시된다. */
@Service
@RequiredArgsConstructor
public class BlockService {
    private final BlockDao blockDao;
    private final MemberDao memberDao;

    @Transactional
    public BlockResponse block(int blockerId, int blockedId) {
        if (blockerId == blockedId) throw new ApiException(ErrorCode.BLOCK_SELF);
        if (memberDao.findById(blockedId) == null) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        try {
            blockDao.insert(blockerId, blockedId);
        } catch (DuplicateKeyException e) {
            throw new ApiException(ErrorCode.ALREADY_BLOCKED);
        }
        // 차단한 사이의 요청은 수락할 수 없으니(BLOCKED_RELATION) 대기로 남기지 않는다
        blockDao.expirePendingBetween(blockerId, blockedId);
        return new BlockResponse(blockedId, true);
    }

    /** 차단 해제 (G3). 차단하지 않은 회원이어도 성공으로 답한다. */
    @Transactional
    public BlockResponse unblock(int blockerId, int blockedId) {
        blockDao.delete(blockerId, blockedId);
        return new BlockResponse(blockedId, false);
    }

    /** 차단 목록 (G4). 탈퇴한 회원도 차단을 풀 수 있게 memberId 는 그대로 준다. */
    @Transactional(readOnly = true)
    public PageResponse<BlockedMemberResponse> getBlocks(int blockerId, Integer page, Integer size) {
        Paging paging = Paging.of(page, size);
        List<BlockedMemberResponse> items = blockDao.findByBlocker(blockerId, paging.size(), paging.offset()).stream().map(row -> {
            boolean withdrawn = Member.WITHDRAWN.equals(row.getAccountStatus());
            return new BlockedMemberResponse(row.getMemberId(),
                    withdrawn ? MemberSummaryResponse.WITHDRAWN_NICKNAME : row.getNickname(),
                    withdrawn ? null : MemberMapping.profileImageUrl(row.getProfileImageKey()), withdrawn,
                    CompanionService.localTime(row.getCreatedAtUtc(), MileageService.KST));
        }).toList();
        return PageResponse.of(items, paging, blockDao.countByBlocker(blockerId));
    }
}
