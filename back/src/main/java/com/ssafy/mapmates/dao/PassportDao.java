package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.passport.StampRow;

/** 여행 여권·여행 지도 (F2, F4). */
@Mapper
public interface PassportDao {
    /** 모집자든 요청자든 내가 완료한 동행. 최근에 완료한 것부터. */
    List<StampRow> findStamps(@Param("memberId") int memberId);
}
