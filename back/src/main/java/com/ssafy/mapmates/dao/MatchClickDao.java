package com.ssafy.mapmates.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/** 추천 결과 클릭 기록 (E4). SQL 은 resources/mapper/MatchClickMapper.xml 에 있다. */
@Mapper
public interface MatchClickDao {
    /** 결과를 만든 검색의 회원. 결과가 없으면 null. */
    Integer findResultOwnerId(@Param("resultId") int resultId);

    int markClicked(@Param("resultId") int resultId);
}
