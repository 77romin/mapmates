package com.ssafy.mapmates.controller;

import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.ssafy.mapmates.common.LoginMember;
import com.ssafy.mapmates.common.LoginUser;
import com.ssafy.mapmates.dto.member.BlockResponse;
import com.ssafy.mapmates.service.BlockService;

import lombok.RequiredArgsConstructor;

@RestController
@RequestMapping("/api/members")
@RequiredArgsConstructor
public class BlockController {
    private final BlockService blockService;

    /** G2 */
    @PostMapping("/{memberId}/block")
    public BlockResponse block(@LoginMember LoginUser user, @PathVariable int memberId) {
        return blockService.block(user.id(), memberId);
    }
}
