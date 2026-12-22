package com.ssafy.mapmates.dao;

import java.util.Collection;
import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.ssafy.mapmates.dto.match.ExplainResultRow;
import com.ssafy.mapmates.dto.match.MatchRun;
import com.ssafy.mapmates.dto.match.PlaceRow;

/** 조건 뽑기(E1)·이유 설명(E3)이 쓰는 기록과 조회. 검색(E2)은 MatchDao 가 맡는다. */
@Mapper
public interface MatchLlmDao {
    /** 문장으로 시작한 실행. criteria 와 결과 수는 검색(E2) 때 채운다. LLM 사용량을 함께 남긴다. */
    int insertExtractRun(@Param("run") MatchRun run, @Param("promptTokens") int promptTokens,
            @Param("completionTokens") int completionTokens, @Param("latencyMs") long latencyMs, @Param("success") boolean success);

    /** 이유 설명 호출의 사용량을 같은 실행에 더한다. llm_success 는 지금까지 모두 성공했을 때만 true 로 남는다. */
    int addUsage(@Param("runId") int runId, @Param("promptTokens") int promptTokens, @Param("completionTokens") int completionTokens,
            @Param("latencyMs") long latencyMs, @Param("success") boolean success);

    /** 해외 도시. 한글·영문 이름이 같은 것. countryCode 가 있으면 그 나라 안에서 찾는다. */
    PlaceRow findCity(@Param("countryCode") String countryCode, @Param("name") String name);

    /** 국내 시도. "부산"이 "부산광역시"에도 맞도록 앞부분이 같은 것을 찾는다. */
    PlaceRow findSido(@Param("name") String name);

    /** 국내 구군. 시도를 모를 때는 전국에서 찾는다. 여러 개면 null 이 되도록 2개까지만 본다. */
    List<PlaceRow> findGuguns(@Param("name") String name);

    /** 실행의 추천 결과. 순위 순서. */
    List<ExplainResultRow> findResults(@Param("runId") int runId);

    /** 모집글 제목. */
    List<PlaceRow> findPostTitles(@Param("postIds") Collection<Integer> postIds);
}
