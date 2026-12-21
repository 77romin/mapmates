package com.ssafy.mapmates.matching.ranking;

import java.util.List;

import com.ssafy.mapmates.matching.model.ScoredCandidate;

public interface Ranker {
    /** 순위대로 정렬해 앞에서 topK 개를 준다. 후보가 모자라도 다른 후보로 채우지 않는다. */
    List<ScoredCandidate> rank(List<ScoredCandidate> candidates, int topK);
}
