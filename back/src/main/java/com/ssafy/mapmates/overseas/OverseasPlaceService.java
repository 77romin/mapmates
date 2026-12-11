package com.ssafy.mapmates.overseas;

import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import com.ssafy.mapmates.dto.Attraction;

import lombok.extern.slf4j.Slf4j;

/**
 * 해외 관광지 데이터.
 * - OpenTripMap (https://opentripmap.io, ODbL): 도시 반경 안의 관광지 목록과 상세(영문 위키 요약, 사진, 주소)
 * - Wikidata / 한국어 위키백과: 한국어 이름과 한국어 소개 글 (있을 때만)
 * 키가 없으면 available() 이 false 이고 아무것도 부르지 않는다.
 */
@Service
@Slf4j
public class OverseasPlaceService {
    public static final String SOURCE = "OPENTRIPMAP";
    /** 위키미디어는 클라이언트를 알 수 있는 User-Agent 를 요구한다 */
    private static final String USER_AGENT = "mapmates/1.0 (travel planner student project)";

    private final RestClient client;

    @Value("${opentripmap.api-key:}")
    private String apiKey;

    /** OpenTripMap 장소 API 주소 (테스트에서 바꿀 수 있게 설정으로 둔다) */
    @Value("${opentripmap.base-url:https://api.opentripmap.com/0.1/en/places/}")
    private String OTM;

    public OverseasPlaceService() {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(10));
        this.client = RestClient.builder().requestFactory(factory).defaultHeader("User-Agent", USER_AGENT).build();
    }

    public boolean available() {
        return apiKey != null && !apiKey.isBlank();
    }

    /** 수집 대상 종류. {OpenTripMap kinds, 최소 평점(rate), 최대 개수} */
    public record KindQuery(String kinds, String rate, int limit) {}

    /** 도시 중심 반경 안의 관광지. 이름 없는 장소는 뺀다. 실패하면 빈 목록. */
    @SuppressWarnings("unchecked")
    public List<Attraction> around(OverseasCity city, KindQuery q) {
        if (!available()) return List.of();
        String url = OTM + "radius?radius=" + city.radiusKm() * 1000 + "&lat=" + city.latitude() + "&lon=" + city.longitude()
                + "&kinds=" + enc(q.kinds()) + "&rate=" + enc(q.rate()) + "&format=json&limit=" + q.limit() + "&apikey=" + enc(apiKey);
        try {
            List<Map<String, Object>> body = client.get().uri(URI.create(url)).retrieve().body(List.class);
            List<Attraction> list = new ArrayList<>();
            for (Map<String, Object> p : body == null ? List.<Map<String, Object>>of() : body) {
                Attraction a = toAttraction(city, p);
                if (a != null) list.add(a);
            }
            return list;
        } catch (Exception e) {
            log.warn("OpenTripMap 목록 조회 실패: {} {} ({})", city.nameEn(), q.kinds(), e.getClass().getSimpleName());
            return List.of();
        }
    }

    /** OpenTripMap 목록 항목 하나를 관광지로 바꾼다. 이름이나 좌표가 없으면 null. */
    @SuppressWarnings("unchecked")
    static Attraction toAttraction(OverseasCity city, Map<String, Object> p) {
        String name = p.get("name") == null ? "" : p.get("name").toString().strip();
        Object xid = p.get("xid");
        if (name.isEmpty() || xid == null || !(p.get("point") instanceof Map<?, ?> point)) return null;
        Object lat = ((Map<String, Object>) point).get("lat"), lon = ((Map<String, Object>) point).get("lon");
        if (!(lat instanceof Number) || !(lon instanceof Number)) return null;
        Attraction a = new Attraction();
        a.setTitle(name.length() > 500 ? name.substring(0, 500) : name);
        a.setTitleEn(a.getTitle());
        a.setContentTypeId(contentType(String.valueOf(p.get("kinds"))));
        a.setCountryCode(city.countryCode());
        a.setCityId(city.cityId());
        a.setSource(SOURCE);
        a.setExternalId(xid.toString());
        a.setLatitude(((Number) lat).doubleValue());
        a.setLongitude(((Number) lon).doubleValue());
        a.setAddr1(city.nameKo() + ", " + city.nameEn());
        return a;
    }

    /**
     * OpenTripMap 분류(kinds, 쉼표 구분)를 관광공사 콘텐츠 타입으로 맞춘다.
     * 12 관광지, 14 문화시설, 28 레포츠, 32 숙박, 38 쇼핑, 39 음식점
     */
    static int contentType(String kinds) {
        String k = kinds == null ? "" : kinds;
        if (k.contains("foods")) return 39;
        if (k.contains("accomodations")) return 32;
        if (k.contains("shops")) return 38;
        if (k.contains("museums") || k.contains("theatres_and_entertainments")) return 14;
        if (k.contains("sport") || k.contains("amusements")) return 28;
        return 12;
    }

    /** 보강 결과: 한국어 이름, 소개 글, 사진, 주소, 사진 출처. 찾지 못한 항목은 null. */
    public record Details(String titleKo, String overview, String image, String address, String imageCredit) {
        public Details(String titleKo, String overview, String image, String address) {
            this(titleKo, overview, image, address, image == null ? null : "사진: Wikimedia Commons");
        }
    }

    /**
     * 상세 정보. 한국어 위키백과 문서가 있으면 한국어 이름·소개 글·사진을 쓰고,
     * 없으면 OpenTripMap 의 영문 위키 요약과 미리보기 사진을 쓴다.
     * OpenTripMap 호출 자체가 실패하면 null (다음 실행에서 다시 시도하도록).
     */
    @SuppressWarnings("unchecked")
    public Details details(String xid) {
        if (!available() || xid == null) return new Details(null, null, null, null, null);
        Map<String, Object> d;
        try {
            d = client.get().uri(URI.create(OTM + "xid/" + enc(xid) + "?apikey=" + enc(apiKey))).retrieve().body(Map.class);
        } catch (Exception e) {
            log.warn("OpenTripMap 상세 조회 실패: {} ({})", xid, e.getClass().getSimpleName());
            return null;
        }
        if (d == null) return null;
        String overview = null, image = null, titleKo = null;
        if (d.get("wikipedia_extracts") instanceof Map<?, ?> w && w.get("text") != null) overview = w.get("text").toString().strip();
        if (d.get("preview") instanceof Map<?, ?> pv && pv.get("source") != null) image = WikimediaImage.fixWidth(pv.get("source").toString());

        Object wikidata = d.get("wikidata");
        if (wikidata != null && !wikidata.toString().isBlank()) {
            String[] ko = koreanLabel(wikidata.toString());
            titleKo = ko[0];
            if (ko[1] != null) {
                String[] summary = koWikiSummary(ko[1]);
                if (summary[0] != null) overview = summary[0];
                if (summary[1] != null) image = summary[1];
            }
        }
        if (overview != null && overview.length() > 9000) overview = overview.substring(0, 9000) + "…";
        return new Details(fit(titleKo, 500), blankToNull(overview), fit(image, 500), address(d.get("address")));
    }

    /** 위키미디어 공용 사진 한 장 {사진 주소, 출처 표기} */
    public record CommonsPhoto(String url, String credit) {}

    /**
     * 위키미디어 공용(Commons)에서 좌표 반경 radiusM 안에서 찍힌 공개 사진 중 가장 가까운 한 장.
     * 위키 문서가 없는 작은 장소의 사진을 채우는 용도다. 정확히 그 장소의 사진이 아닐 수 있다.
     * 출처 표기용으로 작성자와 라이선스를 함께 돌려준다. 없거나 실패하면 null.
     */
    @SuppressWarnings("unchecked")
    public CommonsPhoto commonsNearby(double lat, double lng, int radiusM) {
        try {
            String url = "https://commons.wikimedia.org/w/api.php?action=query&format=json&generator=geosearch&ggsnamespace=6"
                    + "&ggscoord=" + lat + "%7C" + lng + "&ggsradius=" + radiusM + "&ggslimit=10"
                    + "&prop=imageinfo&iiprop=url%7Cmime%7Cextmetadata&iiurlwidth=500&iiextmetadatafilter=Artist%7CLicenseShortName";
            Map<String, Object> body = client.get().uri(URI.create(url)).retrieve().body(Map.class);
            return pickCommons(body);
        } catch (Exception e) {
            log.debug("위키미디어 공용 사진 검색 실패: {},{} ({})", lat, lng, e.getClass().getSimpleName());
            return null;
        }
    }

    /** geosearch 결과에서 가까운 순(index)으로 JPEG/PNG 사진 하나를 고른다 */
    @SuppressWarnings("unchecked")
    static CommonsPhoto pickCommons(Map<String, Object> body) {
        if (body == null || !(body.get("query") instanceof Map<?, ?> q) || !(q.get("pages") instanceof Map<?, ?> pages)) return null;
        List<Map<String, Object>> list = new ArrayList<>();
        for (Object p : pages.values()) if (p instanceof Map<?, ?> m) list.add((Map<String, Object>) m);
        list.sort(java.util.Comparator.comparingInt(m -> m.get("index") instanceof Number n ? n.intValue() : Integer.MAX_VALUE));
        for (Map<String, Object> page : list) {
            if (!(page.get("imageinfo") instanceof List<?> infos) || infos.isEmpty() || !(infos.get(0) instanceof Map<?, ?> info)) continue;
            String mime = String.valueOf(info.get("mime"));
            if (!mime.equals("image/jpeg") && !mime.equals("image/png")) continue; // 도면(svg)·영상·문서는 뺀다
            Object source = info.get("thumburl") != null ? info.get("thumburl") : info.get("url");
            String thumb = source == null ? null : WikimediaImage.fixWidth(source.toString());
            if (thumb == null || thumb.length() > 500) continue;
            String artist = null, license = null;
            if (info.get("extmetadata") instanceof Map<?, ?> meta) {
                artist = metaValue(meta.get("Artist"));
                license = metaValue(meta.get("LicenseShortName"));
            }
            StringBuilder credit = new StringBuilder("사진: ");
            credit.append(artist == null ? "Wikimedia Commons" : artist);
            if (license != null) credit.append(" / ").append(license);
            if (artist != null) credit.append(", Wikimedia Commons");
            return new CommonsPhoto(thumb, fit(credit.toString(), 300) == null ? credit.substring(0, 300) : credit.toString());
        }
        return null;
    }

    /** extmetadata 값({"value": "..."})에서 HTML 태그를 뺀 글자 */
    private static String metaValue(Object node) {
        if (!(node instanceof Map<?, ?> m) || m.get("value") == null) return null;
        String v = m.get("value").toString().replaceAll("<[^>]+>", "").replaceAll("\\s+", " ").strip();
        return v.isEmpty() ? null : v;
    }

    /** Wikidata 에서 {한국어 이름, 한국어 위키백과 문서 제목} */
    @SuppressWarnings("unchecked")
    String[] koreanLabel(String qid) {
        try {
            String url = "https://www.wikidata.org/w/api.php?action=wbgetentities&format=json&props=labels%7Csitelinks"
                    + "&languages=ko&sitefilter=kowiki&ids=" + enc(qid);
            Map<String, Object> body = client.get().uri(URI.create(url)).retrieve().body(Map.class);
            Map<String, Object> entity = (Map<String, Object>) ((Map<String, Object>) body.get("entities")).get(qid);
            String label = null, title = null;
            if (entity.get("labels") instanceof Map<?, ?> labels && labels.get("ko") instanceof Map<?, ?> ko) label = String.valueOf(ko.get("value"));
            if (entity.get("sitelinks") instanceof Map<?, ?> links && links.get("kowiki") instanceof Map<?, ?> kw) title = String.valueOf(kw.get("title"));
            return new String[] { label, title };
        } catch (Exception e) {
            log.debug("Wikidata 조회 실패: {} ({})", qid, e.getClass().getSimpleName());
            return new String[] { null, null };
        }
    }

    /** 한국어 위키백과 요약 {소개 글, 사진} */
    @SuppressWarnings("unchecked")
    String[] koWikiSummary(String title) {
        try {
            String url = "https://ko.wikipedia.org/api/rest_v1/page/summary/" + enc(title.replace(' ', '_')).replace("+", "%20");
            Map<String, Object> body = client.get().uri(URI.create(url)).retrieve().body(Map.class);
            String extract = body.get("extract") == null ? null : body.get("extract").toString().strip();
            String image = null;
            if (body.get("thumbnail") instanceof Map<?, ?> t && t.get("source") != null) image = WikimediaImage.fixWidth(t.get("source").toString());
            return new String[] { blankToNull(extract), image };
        } catch (Exception e) {
            log.debug("위키백과 요약 조회 실패: {} ({})", title, e.getClass().getSimpleName());
            return new String[] { null, null };
        }
    }

    /** OpenTripMap 주소 객체를 "도로 번지, 도시, 국가" 한 줄로 */
    static String address(Object node) {
        if (!(node instanceof Map<?, ?> a)) return null;
        Map<String, String> parts = new LinkedHashMap<>();
        for (String k : new String[] { "road", "house_number", "suburb", "city", "country" }) {
            Object v = a.get(k);
            if (v != null && !v.toString().isBlank()) parts.put(k, v.toString());
        }
        if (parts.isEmpty()) return null;
        String road = parts.containsKey("road") ? parts.get("road") + (parts.containsKey("house_number") ? " " + parts.get("house_number") : "") : null;
        List<String> line = new ArrayList<>();
        if (road != null) line.add(road);
        for (String k : new String[] { "suburb", "city", "country" }) if (parts.containsKey(k)) line.add(parts.get(k));
        return fit(String.join(", ", line), 200);
    }

    private static String enc(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }

    private static String fit(String s, int max) {
        return s == null || s.length() > max ? null : s;
    }
}
