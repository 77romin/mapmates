package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.match.CandidateItemRow;
import com.ssafy.mapmates.dto.match.CandidatePostRow;
import com.ssafy.mapmates.dto.match.MatchResultRow;
import com.ssafy.mapmates.dto.match.MatchRun;
import com.ssafy.mapmates.dto.match.OccupiedRow;

/** 매칭 검색이 읽는 후보와, 실행·결과 기록. */
@Mapper
public interface MatchDao {
    /** 모집 중이고 요청한 나라에 공개 일정이 있는 남의 모집글. 최근 글부터 limit 개. */
    List<CandidatePostRow> findCandidatePosts(@Param("memberId") int memberId,
            @Param("countryCodes") Collection<String> countryCodes, @Param("limit") int limit);

    /** 모집글의 공개 일정 가운데 시각이 정해진 것. */
    List<CandidateItemRow> findCandidateItems(@Param("postIds") Collection<Integer> postIds);

    /** 내가 차단했거나 나를 차단한 회원. */
    List<Integer> findBlockedMemberIds(@Param("memberId") int memberId);

    /** 내가 이미 요청해서 대기 중이거나 확정된 모집글. */
    List<Integer> findActiveApplicationPostIds(@Param("memberId") int memberId);

    /** 이 회원들이 모집자나 동행자로 확정된 일정. */
    List<OccupiedRow> findOccupied(@Param("memberIds") Collection<Integer> memberIds);

    MatchRun findRun(@Param("id") int id);

    int insertRun(MatchRun run);

    int updateRun(MatchRun run);

    int insertResult(MatchResultRow row);
}
