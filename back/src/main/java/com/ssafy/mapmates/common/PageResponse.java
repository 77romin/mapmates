package com.ssafy.mapmates.common;

import java.util.List;

/** 목록 응답 형식 (D28). page 는 1부터 센다. */
public record PageResponse<T>(List<T> items, int page, int size, long total) {
    public static final int DEFAULT_SIZE = 20;
    public static final int MAX_SIZE = 50;

    /** 요청의 page, size 를 허용 범위로 맞춘다. */
    public record Paging(int page, int size) {
        public static Paging of(Integer page, Integer size) {
            int p = page == null || page < 1 ? 1 : page;
            int s = size == null || size < 1 ? DEFAULT_SIZE : Math.min(size, MAX_SIZE);
            return new Paging(p, s);
        }

        public int offset() {
            return (page - 1) * size;
        }
    }

    public static <T> PageResponse<T> of(List<T> items, Paging paging, long total) {
        return new PageResponse<>(items, paging.page(), paging.size(), total);
    }
}
