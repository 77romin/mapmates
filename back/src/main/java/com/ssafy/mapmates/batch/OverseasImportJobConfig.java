package com.ssafy.mapmates.batch;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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

import com.ssafy.mapmates.dao.OverseasDao;
import com.ssafy.mapmates.dto.Attraction;
import com.ssafy.mapmates.overseas.OverseasCity;
import com.ssafy.mapmates.overseas.OverseasPlaceService;
import com.ssafy.mapmates.overseas.OverseasPlaceService.KindQuery;

import lombok.extern.slf4j.Slf4j;

/**
 * 해외 관광지 수집 배치 (청크 처리).
 * cities 테이블의 도시마다 OpenTripMap 에서 반경 안의 관광지를 받아 attractions 에 넣는다.
 * - reader: 도시 목록 (OpenTripMap 키가 없으면 비어 있다)
 * - processor: 도시 하나 -> 종류별 관광지 목록 (같은 장소가 두 종류에 걸리면 하나만 남긴다)
 * - writer: (source, external_id) 기준으로 넣거나 고친다. 다시 돌려도 중복되지 않는다.
 * 한국어 이름·소개 글·사진은 관광지 정보 보강 배치가 이어서 채운다.
 */
@Configuration
@Slf4j
public class OverseasImportJobConfig {
    public static final String JOB_NAME = "overseasImportJob";
    private static final int CHUNK_SIZE = 1; // 도시 하나가 수백 곳이라 도시 단위로 커밋한다

    @Bean
    public Job overseasImportJob(JobRepository jobRepository, Step overseasImportStep) {
        return new JobBuilder(JOB_NAME, jobRepository).start(overseasImportStep).build();
    }

    @Bean
    public Step overseasImportStep(JobRepository jobRepository, PlatformTransactionManager tx,
            ListItemReader<OverseasCity> overseasCityReader, ItemProcessor<OverseasCity, List<Attraction>> overseasImportProcessor,
            ItemWriter<List<Attraction>> overseasImportWriter) {
        return new StepBuilder("overseasImportStep", jobRepository)
                .<OverseasCity, List<Attraction>>chunk(CHUNK_SIZE)
                .transactionManager(tx)
                .reader(overseasCityReader)
                .processor(overseasImportProcessor)
                .writer(overseasImportWriter)
                .build();
    }

    @Bean
    @StepScope
    public ListItemReader<OverseasCity> overseasCityReader(OverseasDao overseasDao, OverseasPlaceService places) {
        if (!places.available()) {
            log.warn("[{}] OpenTripMap 키(opentripmap.api-key)가 없어 건너뜁니다.", JOB_NAME);
            return new ListItemReader<>(List.of());
        }
        return new ListItemReader<>(overseasDao.allCities().stream().map(OverseasCity::from).toList());
    }

    /**
     * kinds 설정 형식: "종류:최소평점:개수" 를 쉼표가 아닌 세미콜론으로 구분.
     * 예) interesting_places:2:150;foods:1:40
     */
    @Bean
    public ItemProcessor<OverseasCity, List<Attraction>> overseasImportProcessor(OverseasPlaceService places,
            @Value("${mapmates.batch.overseas.kinds:interesting_places:2:150;foods:1:40}") String kinds) {
        List<KindQuery> queries = parseKinds(kinds);
        return city -> {
            Map<String, Attraction> byId = new LinkedHashMap<>();
            for (KindQuery q : queries) {
                for (Attraction a : places.around(city, q)) byId.putIfAbsent(a.getExternalId(), a);
            }
            return byId.isEmpty() ? null : new ArrayList<>(byId.values()); // null 이면 쓰기를 건너뛴다
        };
    }

    @Bean
    public ItemWriter<List<Attraction>> overseasImportWriter(OverseasDao overseasDao) {
        return chunk -> {
            for (List<Attraction> list : chunk) {
                list.forEach(overseasDao::upsert);
                if (!list.isEmpty()) log.debug("[{}] 도시 {}: {}곳", JOB_NAME, list.get(0).getCityId(), list.size());
            }
        };
    }

    static List<KindQuery> parseKinds(String spec) {
        List<KindQuery> list = new ArrayList<>();
        for (String part : spec.split(";")) {
            String[] f = part.trim().split(":");
            if (f.length != 3 || f[0].isBlank()) continue;
            list.add(new KindQuery(f[0].trim(), f[1].trim(), Integer.parseInt(f[2].trim())));
        }
        return list;
    }
}
