package com.ssafy.mapmates.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.AdminMemberDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dto.admin.MemberStatusRequest;
import com.ssafy.mapmates.dto.admin.MemberStatusResponse;
import com.ssafy.mapmates.dto.member.Member;

import lombok.RequiredArgsConstructor;

/** 계정 정지·해제 (H10). 정지된 회원은 로그인할 수 없고, 이미 받은 토큰도 다음 요청부터 막힌다 (LoginMemberResolver). */
@Service
@RequiredArgsConstructor
public class AdminMemberService {
    private final AdminMemberDao adminMemberDao;
    private final MemberDao memberDao;

    @Transactional
    public MemberStatusResponse changeStatus(int adminId, int memberId, MemberStatusRequest req) {
        Member member = memberDao.findById(memberId);
        if (member == null || Member.WITHDRAWN.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (req.reportId() != null) {
            Integer reported = adminMemberDao.findReportedMember(req.reportId());
            if (reported == null) throw new ApiException(ErrorCode.REPORT_NOT_FOUND);
            if (reported != memberId) throw new ApiException(ErrorCode.INVALID_REQUEST, "이 회원에 대한 신고가 아니에요");
        }
        // 관리자 계정은 이 API 로 정지하지 않는다. 자기 자신도 여기에 걸린다.
        if (adminMemberDao.updateStatus(memberId, req.status().name()) == 0) {
            throw new ApiException(ErrorCode.MEMBER_STATUS_UNCHANGEABLE);
        }
        if (req.reportId() != null && req.status() == MemberStatusRequest.Status.SUSPENDED) {
            adminMemberDao.markReportDone(req.reportId(), adminId);
        }
        return new MemberStatusResponse(memberId, req.status().name());
    }
}
