package com.ssafy.mapmates.dto.mate;

import lombok.Data;

/** 요청에서 고른 일정의 비용 합계. 내부용. */
@Data
public class SelectedCost {
    private String currency;
    private long totalCost;
    /** 비용을 모르는 일정 수 */
    private int unknownCount;
}
