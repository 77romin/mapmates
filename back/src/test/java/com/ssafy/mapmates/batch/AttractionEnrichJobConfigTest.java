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
import com.ssafy.mapmates.dto.Attraction;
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
        ItemProcessor<Attraction, EnrichResult> processor = config.attractionEnrichProcessor(info);

        EnrichResult r = processor.process(attraction(1, null, "이미 있는 소개 글입니다"));

        assertEquals("http://img/1.jpg", r.imageUrl());
        assertNull(r.overview());
        verify(info, never()).tourOverview(anyInt());
    }

    @Test
    void 찾은_값만_저장하고_확인_기록은_모두_남긴다() throws Exception {
        AttractionDao dao = mock(AttractionDao.class);
        ItemWriter<EnrichResult> writer = config.attractionEnrichWriter(dao);

        writer.write(new Chunk<>(List.of(
                new EnrichResult(1, "http://img/1.jpg", null),
                new EnrichResult(2, null, null))));

        verify(dao).updateImage(1, "http://img/1.jpg");
        verify(dao, never()).updateOverview(anyInt(), org.mockito.ArgumentMatchers.anyString());
        verify(dao).saveEnrichLog(1, true, false);
        verify(dao).saveEnrichLog(2, false, false);
    }
}
