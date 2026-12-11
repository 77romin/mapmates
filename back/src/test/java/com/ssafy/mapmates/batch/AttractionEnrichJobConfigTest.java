package com.ssafy.mapmates.batch;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.batch.infrastructure.item.Chunk;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;

import com.ssafy.mapmates.dao.AttractionDao;
import com.ssafy.mapmates.dao.OverseasDao;
import com.ssafy.mapmates.dto.Attraction;
import com.ssafy.mapmates.overseas.OverseasPlaceService;
import com.ssafy.mapmates.service.InfoService;

/** 관광지 보강 배치: 빠진 항목만 API 로 찾고, 찾지 못해도 확인 기록을 남기는지 */
class AttractionEnrichJobConfigTest {
    private final AttractionEnrichJobConfig config = new AttractionEnrichJobConfig();

    private static Attraction attraction(int no, String image, String overview) {
        Attraction a = new Attraction();
        a.setNo(no);
        a.setContentId(1000 + no);
        a.setFirstImage1(image);
        a.setOverview(overview);
        return a;
    }

    @Test
    void 사진만_비어_있으면_사진만_찾는다() throws Exception {
        InfoService info = mock(InfoService.class);
        when(info.tourImage(1001)).thenReturn("http://img/1.jpg");
        ItemProcessor<Attraction, EnrichResult> processor = config.attractionEnrichProcessor(info, mock(OverseasPlaceService.class));

        EnrichResult r = processor.process(attraction(1, null, "이미 있는 소개 글입니다"));

        assertEquals("http://img/1.jpg", r.imageUrl());
        assertNull(r.overview());
        verify(info, never()).tourOverview(anyInt());
    }

    @Test
    void 찾은_값만_저장하고_확인_기록은_모두_남긴다() throws Exception {
        AttractionDao dao = mock(AttractionDao.class);
        ItemWriter<EnrichResult> writer = config.attractionEnrichWriter(dao, mock(OverseasDao.class));

        writer.write(new Chunk<>(List.of(
                new EnrichResult(1, "http://img/1.jpg", null),
                new EnrichResult(2, null, null))));

        verify(dao).updateImage(1, "http://img/1.jpg");
        verify(dao, never()).updateOverview(anyInt(), org.mockito.ArgumentMatchers.anyString());
        verify(dao).saveEnrichLog(1, true, false);
        verify(dao).saveEnrichLog(2, false, false);
    }

    @Test
    void 해외_관광지는_OpenTripMap_상세로_채우고_한국어_이름도_저장한다() throws Exception {
        OverseasPlaceService overseas = mock(OverseasPlaceService.class);
        when(overseas.details("N123")).thenReturn(new OverseasPlaceService.Details("에펠 탑", "파리의 철탑", "http://img/e.jpg", "Champ de Mars, Paris, France"));
        InfoService info = mock(InfoService.class);
        Attraction a = attraction(3, null, null);
        a.setContentId(null);
        a.setSource(OverseasPlaceService.SOURCE);
        a.setExternalId("N123");

        EnrichResult r = config.attractionEnrichProcessor(info, overseas).process(a);

        assertEquals("에펠 탑", r.title());
        assertEquals("http://img/e.jpg", r.imageUrl());
        verify(info, never()).tourImage(anyInt());

        AttractionDao dao = mock(AttractionDao.class);
        OverseasDao overseasDao = mock(OverseasDao.class);
        config.attractionEnrichWriter(dao, overseasDao).write(new Chunk<>(List.of(r)));
        verify(overseasDao).updateTitle(3, "에펠 탑");
        verify(overseasDao).updateAddress(3, "Champ de Mars, Paris, France");
        verify(dao).saveEnrichLog(3, true, true);
    }

    @Test
    void 위키_사진이_없으면_근처_공용_사진과_출처를_저장한다() throws Exception {
        OverseasPlaceService overseas = mock(OverseasPlaceService.class);
        when(overseas.details("N7")).thenReturn(new OverseasPlaceService.Details(null, null, null, null));
        when(overseas.commonsNearby(35.0, 139.0, AttractionEnrichJobConfig.COMMONS_RADIUS_M))
                .thenReturn(new OverseasPlaceService.CommonsPhoto("http://img/c.jpg", "사진: Jane / CC BY 4.0, Wikimedia Commons"));
        Attraction a = attraction(7, null, "소개 글이 이미 있습니다");
        a.setSource(OverseasPlaceService.SOURCE);
        a.setExternalId("N7");
        a.setLatitude(35.0);
        a.setLongitude(139.0);

        EnrichResult r = config.attractionEnrichProcessor(mock(InfoService.class), overseas).process(a);
        assertEquals("http://img/c.jpg", r.imageUrl());

        OverseasDao overseasDao = mock(OverseasDao.class);
        config.attractionEnrichWriter(mock(AttractionDao.class), overseasDao).write(new Chunk<>(List.of(r)));
        verify(overseasDao).updateImageCredit(7, "사진: Jane / CC BY 4.0, Wikimedia Commons");
    }
}
