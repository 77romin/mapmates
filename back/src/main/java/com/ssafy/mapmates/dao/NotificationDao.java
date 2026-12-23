package com.ssafy.mapmates.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.notification.NotificationRow;

@Mapper
public interface NotificationDao {
    /** 최근 days 일 안의 알림을 새것부터 size 개 준다. 내가 차단한 회원이 한 일은 뺀다. */
    List<NotificationRow> findRecent(@Param("memberId") int memberId, @Param("days") int days, @Param("size") int size);
}
