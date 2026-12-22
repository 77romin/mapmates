package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.mileage.MileageEntry;
import com.ssafy.mapmates.dto.mileage.MileageRow;

/** 마일리지 이력 (F3, H8, H9) 과 적립 (UC21). */
@Mapper
public interface MileageDao {
    /** 같은 키로 이미 적립했으면 0 을 준다. */
    int insertIfAbsent(MileageEntry entry);

    int insert(MileageEntry entry);

    /** 합계가 0 아래로 내려가면 바꾸지 않고 0 을 준다. */
    int addToTotal(@Param("memberId") int memberId, @Param("amount") int amount);

    Integer totalOf(@Param("memberId") int memberId);

    /** memberId 가 null 이면 모든 회원. */
    List<MileageRow> find(@Param("memberId") Integer memberId, @Param("size") int size, @Param("offset") int offset);

    long count(@Param("memberId") Integer memberId);
}
