package com.ssafy.mapmates.service;

import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.BlockDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.member.BlockResponse;

import lombok.RequiredArgsConstructor;

/** 차단 (G2). 이미 확정된 동행은 그대로 남고, 동행 목록에서 blocked 로 표시된다. */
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
        return new BlockResponse(blockedId, true);
    }
}
