package com.ssafy.mapmates.batch;

/** 관광지 보강 배치에서 장소 하나를 확인한 결과. 찾지 못한 값은 null. */
public record EnrichResult(int attractionNo, String imageUrl, String overview) {
    public boolean imageFound() { return imageUrl != null; }
    public boolean overviewFound() { return overview != null; }
}
