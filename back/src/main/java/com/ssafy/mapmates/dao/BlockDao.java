package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.member.BlockedRow;

@Mapper
public interface BlockDao {
    int insert(@Param("blockerId") int blockerId, @Param("blockedId") int blockedId);

    /** 두 회원 사이의 대기 요청을 어느 쪽이 보냈든 EXPIRED 로 바꾼다. 바뀐 건수를 준다. */
    int expirePendingBetween(@Param("a") int a, @Param("b") int b);

    int delete(@Param("blockerId") int blockerId, @Param("blockedId") int blockedId);

    List<BlockedRow> findByBlocker(@Param("blockerId") int blockerId, @Param("size") int size, @Param("offset") int offset);

    long countByBlocker(@Param("blockerId") int blockerId);
}
