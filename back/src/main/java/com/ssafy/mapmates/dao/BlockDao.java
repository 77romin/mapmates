package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.member.BlockedRow;

@Mapper
public interface BlockDao {
    int insert(@Param("blockerId") int blockerId, @Param("blockedId") int blockedId);

    int delete(@Param("blockerId") int blockerId, @Param("blockedId") int blockedId);

    List<BlockedRow> findByBlocker(@Param("blockerId") int blockerId, @Param("size") int size, @Param("offset") int offset);

    long countByBlocker(@Param("blockerId") int blockerId);
}
