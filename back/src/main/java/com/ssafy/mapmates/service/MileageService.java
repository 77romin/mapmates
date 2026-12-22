package com.ssafy.mapmates.service;

import java.util.List;
import java.util.UUID;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.CompanionDao;
import com.ssafy.mapmates.dao.MemberDao;
import com.ssafy.mapmates.dao.MileageDao;
import com.ssafy.mapmates.dto.mate.ApplicationState;
import com.ssafy.mapmates.dto.member.Member;
import com.ssafy.mapmates.dto.mileage.AdminMileageItemResponse;
import com.ssafy.mapmates.dto.mileage.MileageCorrectionRequest;
import com.ssafy.mapmates.dto.mileage.MileageCorrectionResponse;
import com.ssafy.mapmates.dto.mileage.MileageEntry;
import com.ssafy.mapmates.dto.mileage.MileageItemResponse;

import lombok.RequiredArgsConstructor;

/** 마일리지 적립 (UC21), 내 이력 (F3), 관리자 정정·조회 (H8, H9). 합계는 members.total_mileage 에 함께 둔다. */
@Service
@RequiredArgsConstructor
public class MileageService {
    public static final int EARN_PER_COMPLETION = 100;
    static final String KST = "Asia/Seoul";
    private static final String EARN = "EARN";
    private static final String CORRECTION = "CORRECTION";

    private final MileageDao mileageDao;
    private final MemberDao memberDao;
    private final CompanionDao companionDao;

    /** 동행을 완료한 두 사람에게 적립한다. 같은 동행으로 두 번 적립되지 않는다. 완료 처리와 같은 트랜잭션에서 부른다. */
    public void earnForCompletion(int applicationId, int hostId, int applicantId) {
        for (int memberId : new int[] { hostId, applicantId }) {
            MileageEntry entry = new MileageEntry();
            entry.setMemberId(memberId);
            entry.setApplicationId(applicationId);
            entry.setEventType(EARN);
            entry.setAmount(EARN_PER_COMPLETION);
            entry.setIdempotencyKey(EARN + ":" + applicationId + ":" + memberId);
            if (mileageDao.insertIfAbsent(entry) == 1) mileageDao.addToTotal(memberId, EARN_PER_COMPLETION);
        }
    }

    @Transactional(readOnly = true)
    public PageResponse<MileageItemResponse> getMine(int memberId, Integer page, Integer size) {
        Paging paging = Paging.of(page, size);
        List<MileageItemResponse> items = mileageDao.find(memberId, paging.size(), paging.offset()).stream()
                .map(row -> new MileageItemResponse(row.getLedgerId(), row.getApplicationId(), row.getEventType(), row.getAmount(),
                        row.getReason(), CompanionService.localTime(row.getCreatedAtUtc(), KST)))
                .toList();
        return PageResponse.of(items, paging, mileageDao.count(memberId));
    }

    @Transactional(readOnly = true)
    public PageResponse<AdminMileageItemResponse> getForAdmin(Integer memberId, Integer page, Integer size) {
        Paging paging = Paging.of(page, size);
        List<AdminMileageItemResponse> items = mileageDao.find(memberId, paging.size(), paging.offset()).stream()
                .map(row -> new AdminMileageItemResponse(row.getLedgerId(), row.getMemberId(), ReviewService.nickname(row.getNickname()),
                        row.getApplicationId(), row.getEventType(), row.getAmount(), row.getReason(),
                        CompanionService.localTime(row.getCreatedAtUtc(), KST)))
                .toList();
        return PageResponse.of(items, paging, mileageDao.count(memberId));
    }

    /** 마일리지 정정 (H8). 이력은 고치지 않고 정정 한 줄을 더한다. 합계가 0 아래로 내려가는 정정은 받지 않는다. */
    @Transactional
    public MileageCorrectionResponse correct(MileageCorrectionRequest req) {
        if (req.amount() == 0) throw new ApiException(ErrorCode.INVALID_REQUEST, "정정할 마일리지는 0 이 아니어야 해요");
        Member member = memberDao.findById(req.memberId());
        if (member == null || Member.WITHDRAWN.equals(member.getAccountStatus())) throw new ApiException(ErrorCode.MEMBER_NOT_FOUND);
        if (req.applicationId() != null) {
            ApplicationState state = companionDao.findState(req.applicationId());
            if (state == null) throw new ApiException(ErrorCode.APPLICATION_NOT_FOUND);
            // 정정 이력에 남의 동행이 붙지 않게, 그 회원이 낀 동행만 받는다
            if (!state.isParticipant(req.memberId())) {
                throw new ApiException(ErrorCode.INVALID_REQUEST, "이 회원이 참여한 동행이 아니에요");
            }
        }
        if (mileageDao.addToTotal(req.memberId(), req.amount()) == 0) throw new ApiException(ErrorCode.MILEAGE_INSUFFICIENT);

        MileageEntry entry = new MileageEntry();
        entry.setMemberId(req.memberId());
        entry.setApplicationId(req.applicationId());
        entry.setEventType(CORRECTION);
        entry.setAmount(req.amount());
        entry.setIdempotencyKey(CORRECTION + ":" + UUID.randomUUID());
        entry.setReason(req.reason().strip());
        mileageDao.insert(entry);
        return new MileageCorrectionResponse(entry.getId(), req.memberId(), mileageDao.totalOf(req.memberId()));
    }
}
