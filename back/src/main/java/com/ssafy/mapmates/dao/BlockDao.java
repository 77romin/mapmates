package com.ssafy.mapmates.dao;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface BlockDao {
    int insert(@Param("blockerId") int blockerId, @Param("blockedId") int blockedId);
}
