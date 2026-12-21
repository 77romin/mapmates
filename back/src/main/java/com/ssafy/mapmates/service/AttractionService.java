package com.ssafy.mapmates.service;

import java.util.List;
import java.util.Locale;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.ssafy.mapmates.common.ApiException;
import com.ssafy.mapmates.common.ErrorCode;
import com.ssafy.mapmates.common.PageResponse;
import com.ssafy.mapmates.common.PageResponse.Paging;
import com.ssafy.mapmates.dao.AttractionDao;
import com.ssafy.mapmates.dto.attraction.AttractionResponse;
import com.ssafy.mapmates.dto.attraction.AttractionRow;
import com.ssafy.mapmates.dto.attraction.AttractionSearch;

import lombok.RequiredArgsConstructor;

/** 장소 검색 (B7). 일정에 넣을 장소를 고를 때 쓴다. */
@Service
@RequiredArgsConstructor
public class AttractionService {
    private final AttractionDao attractionDao;

    @Transactional(readOnly = true)
    public PageResponse<AttractionResponse> search(AttractionSearch raw, Integer page, Integer size) {
        AttractionSearch q = normalize(raw);
        // 조건 없이 전체를 훑지 않게, 검색어나 지역 중 하나는 받는다.
        if (q.keyword() == null && q.cityId() == null && q.areaCode() == null) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "검색어나 지역을 하나 이상 넣어 주세요");
        }
        Paging paging = Paging.of(page, size);
        List<AttractionResponse> items = attractionDao.search(q, paging.size(), paging.offset()).stream()
                .map(AttractionService::toResponse)
                .toList();
        return PageResponse.of(items, paging, attractionDao.count(q));
    }

    static AttractionSearch normalize(AttractionSearch q) {
        String keyword = q.keyword() == null || q.keyword().isBlank() ? null : q.keyword().trim();
        if (keyword != null && keyword.length() > 50) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "검색어는 50자까지 쓸 수 있어요");
        }
        String country = q.countryCode() == null || q.countryCode().isBlank() ? null
                : q.countryCode().trim().toUpperCase(Locale.ROOT);
        if (country != null && !country.matches("^[A-Z]{2}$")) {
            throw new ApiException(ErrorCode.INVALID_REQUEST, "나라 코드는 KR 처럼 2글자로 써 주세요");
        }
        return new AttractionSearch(keyword, country, q.cityId(), q.areaCode(), q.siGunGuCode(), q.contentTypeId());
    }

    private static AttractionResponse toResponse(AttractionRow r) {
        String image = r.getFirstImage1() == null || r.getFirstImage1().isBlank() ? null : r.getFirstImage1();
        return new AttractionResponse(r.getNo(), r.getTitle(), image, r.getAddr1(), r.getLatitude(), r.getLongitude(),
                r.getCountryCode(), r.getCityId(), r.getAreaCode(), r.getSiGunGuCode(), r.getContentTypeId());
    }
}
