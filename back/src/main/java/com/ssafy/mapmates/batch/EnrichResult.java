package com.ssafy.mapmates.batch;

/**
 * 관광지 보강 배치에서 장소 하나를 확인한 결과. 찾지 못한 값은 null.
 * title, address, imageCredit 은 해외 관광지(한국어 이름, 현지 주소, 사진 출처)에서만 채운다.
 */
public record EnrichResult(int attractionNo, String imageUrl, String overview, String title, String address, String imageCredit) {
    public EnrichResult(int attractionNo, String imageUrl, String overview) {
        this(attractionNo, imageUrl, overview, null, null, null);
    }

    public boolean imageFound() { return imageUrl != null; }
    public boolean overviewFound() { return overview != null; }
}
