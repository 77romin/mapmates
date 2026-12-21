package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.attraction.AttractionRow;
import com.ssafy.mapmates.dto.attraction.AttractionSearch;

/** 장소(attractions) 검색. SQL 은 resources/mapper/AttractionMapper.xml 에 있다. */
@Mapper
public interface AttractionDao {
    List<AttractionRow> search(@Param("q") AttractionSearch search, @Param("size") int size, @Param("offset") int offset);

    long count(@Param("q") AttractionSearch search);
}
