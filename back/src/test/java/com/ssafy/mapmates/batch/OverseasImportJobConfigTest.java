package com.ssafy.mapmates.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;

import com.ssafy.mapmates.dto.Attraction;
import com.ssafy.mapmates.overseas.OverseasCity;
import com.ssafy.mapmates.overseas.OverseasPlaceService;
import com.ssafy.mapmates.overseas.OverseasPlaceService.KindQuery;

/** 해외 관광지 수집 배치: 설정 해석과 중복 제거 */
class OverseasImportJobConfigTest {
    private final OverseasImportJobConfig config = new OverseasImportJobConfig();
    private final OverseasCity tokyo = new OverseasCity(1, "JP", "도쿄", "Tokyo", 35.68, 139.77, 10);

    private static Attraction place(String xid) {
        Attraction a = new Attraction();
        a.setExternalId(xid);
        return a;
    }

    @Test
    void 종류_설정을_해석한다() {
        List<KindQuery> q = OverseasImportJobConfig.parseKinds("interesting_places:2:150; foods:1:40;잘못된값");
        assertEquals(2, q.size());
        assertEquals(new KindQuery("foods", "1", 40), q.get(1));
    }

    @Test
    void 두_종류에_걸린_장소는_한_번만_넣는다() throws Exception {
        OverseasPlaceService places = mock(OverseasPlaceService.class);
        when(places.around(any(), any())).thenReturn(List.of(place("A"), place("B")), List.of(place("B"), place("C")));

        List<Attraction> result = config.overseasImportProcessor(places, "interesting_places:2:10;foods:1:10").process(tokyo);

        assertEquals(List.of("A", "B", "C"), result.stream().map(Attraction::getExternalId).toList());
    }

    @Test
    void 받은_장소가_없으면_건너뛴다() throws Exception {
        OverseasPlaceService places = mock(OverseasPlaceService.class);
        when(places.around(any(), any())).thenReturn(List.of());
        assertNull(config.overseasImportProcessor(places, "foods:1:10").process(tokyo));
    }
}
