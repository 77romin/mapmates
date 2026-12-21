package com.ssafy.mapmates.matching.model;

/** 선호 예산 범위(원). 비운 쪽은 제한이 없다. */
public record BudgetRange(Long minKrw, Long maxKrw) {
    public BudgetRange {
        if ((minKrw != null && minKrw < 0) || (maxKrw != null && maxKrw < 0)
                || (minKrw != null && maxKrw != null && maxKrw < minKrw)) {
            throw new IllegalArgumentException("Invalid budget range");
        }
    }
}
