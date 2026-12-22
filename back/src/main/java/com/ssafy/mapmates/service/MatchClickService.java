package com.ssafy.mapmates.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.dao.MatchClickDao;

import lombok.RequiredArgsConstructor;

/** 추천 결과 클릭 기록 (E4). AI 성능 평가에서 클릭률을 셀 때 쓴다. */
@Service
@RequiredArgsConstructor
public class MatchClickService {
    private final MatchClickDao matchClickDao;

    @Transactional
    public void click(int memberId, int resultId) {
        Integer owner = matchClickDao.findResultOwnerId(resultId);
        if (owner == null) throw new ApiException(ErrorCode.NOT_FOUND, "없는 추천 결과예요");
        if (owner != memberId) throw new ApiException(ErrorCode.FORBIDDEN, "내 추천 결과가 아니에요");
        matchClickDao.markClicked(resultId);
    }
}
