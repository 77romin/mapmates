package com.ssafy.mapmates.batch;

import org.springframework.batch.core.configuration.annotation.StepScope;
import org.springframework.batch.core.job.Job;
import org.springframework.batch.core.job.builder.JobBuilder;
import org.springframework.batch.core.repository.JobRepository;
import org.springframework.batch.core.step.Step;
import org.springframework.batch.core.step.builder.StepBuilder;
import org.springframework.batch.infrastructure.item.ItemProcessor;
import org.springframework.batch.infrastructure.item.ItemWriter;
import org.springframework.batch.infrastructure.item.support.ListItemReader;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.transaction.PlatformTransactionManager;

import com.ssafy.mapmates.dao.AttractionDao;
import com.ssafy.mapmates.dao.OverseasDao;
import com.ssafy.mapmates.dto.Attraction;
import com.ssafy.mapmates.overseas.OverseasPlaceService;
import com.ssafy.mapmates.service.InfoService;

import lombok.extern.slf4j.Slf4j;

/**
 * 관광지 정보 보강 배치 (청크 처리).
 * 대표 사진이나 소개 글이 빈 관광지를 골라 채운다.
 * 국내는 한국관광공사 API, 해외(OpenTripMap)는 OpenTripMap 상세와 한국어 위키백과로 채운다. (해외는 한국어 이름과 주소도 함께)
 * - reader: 비어 있고, 최근 recheck-days 안에 확인한 적 없는 장소를 limit 개까지 읽는다.
 * - processor: 빠진 항목만 API 로 찾는다.
 * - writer: 찾은 값을 저장하고, 찾지 못했더라도 확인 기록을 남겨 다음 실행에서 다시 묻지 않는다.
 * 상세 화면에서 하나씩 채우던 방식은 그대로 두고, 이 배치가 미리 채워 둔다.
 */
@Configuration
@Slf4j
public class AttractionEnrichJobConfig {
    public static final String JOB_NAME = "attractionEnrichJob";
    private static final int CHUNK_SIZE = 20;
    /** 위키미디어 공용 사진을 찾는 반경(m). 넓히면 사진은 늘지만 다른 건물 사진일 가능성도 커진다 */
    static final int COMMONS_RADIUS_M = 60;

    @Bean
    public Job attractionEnrichJob(JobRepository jobRepository, Step attractionEnrichStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(attractionEnrichStep).build();
    }

    @Bean
    public Step attractionEnrichStep(JobRepository jobRepository, PlatformTransactionManager tx,
            ListItemReader<Attraction> attractionEnrichReader, ItemProcessor<Attraction, EnrichResult> attractionEnrichProcessor,
            ItemWriter<EnrichResult> attractionEnrichWriter) {
        return new StepBuilder("attractionEnrichStep", jobRepository)
                .<Attraction, EnrichResult>chunk(CHUNK_SIZE)
                .transactionManager(tx)
                .reader(attractionEnrichReader)
                .processor(attractionEnrichProcessor)
                .writer(attractionEnrichWriter)
                .build();
    }

    /** 실행할 때마다 새로 대상 목록을 읽도록 StepScope 로 둔다. API 키가 없으면 아무것도 읽지 않는다. */
    @Bean
    @StepScope
    public ListItemReader<Attraction> attractionEnrichReader(AttractionDao attractionDao, InfoService infoService,
            OverseasPlaceService overseas,
            @Value("${mapmates.batch.enrich.limit}") int limit, @Value("${mapmates.batch.enrich.recheck-days}") int recheckDays,
            @Value("${mapmates.batch.enrich.overseas-limit:1000}") int overseasLimit) {
        boolean domestic = infoService.tourApiAvailable(), abroad = overseas.available();
        if (!domestic) log.warn("[{}] 공공데이터포털 키(datago.service-key)가 없어 국내 관광지는 건너뜁니다.", JOB_NAME);
        if (!abroad) log.warn("[{}] OpenTripMap 키(opentripmap.api-key)가 없어 해외 관광지는 건너뜁니다.", JOB_NAME);
        if (!domestic && !abroad) return new ListItemReader<>(java.util.List.of());
        // 국내(공공데이터 일일 한도)와 해외(OpenTripMap)는 호출 한도가 달라 따로 센다
        java.util.List<Attraction> targets = new java.util.ArrayList<>();
        if (domestic) targets.addAll(attractionDao.findEnrichTargets(true, false, recheckDays, limit));
        if (abroad) targets.addAll(attractionDao.findEnrichTargets(false, true, recheckDays, overseasLimit));
        log.info("[{}] 대상 {}곳", JOB_NAME, targets.size());
        return new ListItemReader<>(targets);
    }

    @Bean
    public ItemProcessor<Attraction, EnrichResult> attractionEnrichProcessor(InfoService infoService, OverseasPlaceService overseas) {
        return a -> {
            if (OverseasPlaceService.SOURCE.equals(a.getSource())) {
                OverseasPlaceService.Details d = overseas.details(a.getExternalId());
                if (d == null) return null; // 호출 실패: 확인 기록을 남기지 않고 다음 실행에서 다시 시도한다
                String image = null, credit = null;
                if (isBlank(a.getFirstImage1())) {
                    image = d.image();
                    credit = d.imageCredit();
                    if (image == null) { // 위키 문서 사진이 없으면 근처에서 찍힌 위키미디어 공용 사진으로 채운다
                        OverseasPlaceService.CommonsPhoto photo = overseas.commonsNearby(a.getLatitude(), a.getLongitude(), COMMONS_RADIUS_M);
                        if (photo != null) {
                            image = photo.url();
                            credit = photo.credit();
                        }
                    }
                }
                return new EnrichResult(a.getNo(), image, isBlank(a.getOverview()) ? d.overview() : null, d.titleKo(), d.address(), credit);
            }
            String image = isBlank(a.getFirstImage1()) ? infoService.tourImage(a.getContentId()) : null;
            String overview = isBlank(a.getOverview()) ? infoService.tourOverview(a.getContentId()) : null;
            return new EnrichResult(a.getNo(), image, overview);
        };
    }

    @Bean
    public ItemWriter<EnrichResult> attractionEnrichWriter(AttractionDao attractionDao, OverseasDao overseasDao) {
        return chunk -> {
            int images = 0, overviews = 0;
            for (EnrichResult r : chunk) {
                if (r.imageFound()) {
                    attractionDao.updateImage(r.attractionNo(), r.imageUrl());
                    images++;
                }
                if (r.overviewFound()) {
                    attractionDao.updateOverview(r.attractionNo(), r.overview());
                    overviews++;
                }
                if (r.title() != null) overseasDao.updateTitle(r.attractionNo(), r.title());
                if (r.address() != null) overseasDao.updateAddress(r.attractionNo(), r.address());
                if (r.imageFound() && r.imageCredit() != null) overseasDao.updateImageCredit(r.attractionNo(), r.imageCredit());
                attractionDao.saveEnrichLog(r.attractionNo(), r.imageFound(), r.overviewFound());
            }
            log.debug("[{}] {}곳 확인 (사진 {}, 소개 글 {})", JOB_NAME, chunk.size(), images, overviews);
        };
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
