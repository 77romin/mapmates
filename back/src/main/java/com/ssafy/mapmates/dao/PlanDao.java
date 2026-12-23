package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.plan.CityRow;
import com.ssafy.mapmates.dto.plan.Plan;
import com.ssafy.mapmates.dto.plan.PlanItem;
import com.ssafy.mapmates.dto.plan.PlanSummaryRow;

/** 여행 일정(plans)과 일정 항목(plan_items). SQL 은 resources/mapper/PlanMapper.xml 에 있다. */
@Mapper
public interface PlanDao {
    /** 일정 줄을 잠근다 (FOR UPDATE). 없으면 null. 회원 줄과 함께 잡을 때는 회원 줄을 먼저 잡는다. */
    Integer lockPlan(@Param("planId") int planId);

    /** 일정 하나. 붙은 모집글 ID(postId)도 함께 읽는다. 없으면 null. */
    Plan findById(@Param("id") int id);

    /** 내 일정 목록. 최근에 만든 것부터. */
    List<PlanSummaryRow> findByMember(@Param("memberId") int memberId,
            @Param("size") int size, @Param("offset") int offset);

    long countByMember(@Param("memberId") int memberId);

    /** 넣은 뒤 plan.id 에 새 ID 를 채운다. */
    int insert(Plan plan);

    /** version 이 같을 때만 고치고 version 을 1 올린다. 고친 줄 수를 돌려준다 (0 이면 다른 곳에서 먼저 고침). */
    int updateIfVersion(Plan plan);

    /** 항목은 ON DELETE CASCADE 로 같이 지워진다. */
    int delete(@Param("id") int id);

    /** 일정 항목 목록. 날짜·순서대로, 장소 정보와 잠김 여부를 함께 읽는다. */
    List<PlanItem> findItems(@Param("planId") int planId);

    int insertItems(@Param("items") List<PlanItem> items);

    /** 여러 항목을 UPDATE 한 번으로 고친다 (반복문 안 쿼리 금지, 컨벤션 3.1). */
    int updateItems(@Param("items") List<PlanItem> items);

    int deleteItems(@Param("planId") int planId, @Param("ids") Collection<Integer> ids);

    /** 동행 요청에 들어간 항목 ID. 이 항목은 지우거나 핵심 내용을 바꿀 수 없다. */
    List<Integer> findLockedItemIds(@Param("planId") int planId);

    List<Integer> findReferencedItemIds(@Param("planId") int planId);

    /** 있는 장소 번호만 돌려준다. */
    List<Integer> findExistingAttractionNos(@Param("nos") Collection<Integer> nos, @Param("memberId") int memberId);

    void ensureCountry(@Param("code") String code, @Param("ko") String ko, @Param("en") String en);
    void ensureRegion(@Param("code") String code, @Param("name") String name, @Param("zone") String zone,
            @Param("lat") double lat, @Param("lng") double lng);
    int findRegion(@Param("code") String code, @Param("zone") String zone);
    void deleteUnusedPins(@Param("nos") Collection<Integer> nos, @Param("memberId") int memberId);
    void insertPins(@Param("pins") List<PlanItem> pins, @Param("plan") Plan plan, @Param("code") String code);

    CityRow findCity(@Param("cityId") int cityId);

    int countAttractionsOutside(@Param("nos") Collection<Integer> nos, @Param("countryCode") String countryCode);
}
