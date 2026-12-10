package com.ssafy.mapmates.batch;

import java.sql.Connection;
import java.sql.ResultSet;

import javax.sql.DataSource;

import org.springframework.beans.factory.InitializingBean;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.stereotype.Component;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

/**
 * 배치에 필요한 테이블을 서버 시작 시 한 번 준비한다.
 * - Spring Batch 메타데이터 테이블(BATCH_*): 없을 때만 Spring Batch 가 제공하는 MySQL 스크립트로 만든다.
 * - attraction_enrich_log: 관광지 보강 배치가 이미 확인한 장소를 기록한다.
 * 이미 schema.sql 로 DB 를 만든 환경에서도 따로 SQL 을 돌리지 않아도 되게 하기 위함이다.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class BatchSchemaInitializer implements InitializingBean {
    private final DataSource dataSource;

    @Override
    public void afterPropertiesSet() throws Exception {
        if (!tableExists("BATCH_JOB_INSTANCE")) {
            new ResourceDatabasePopulator(new ClassPathResource("org/springframework/batch/core/schema-mysql.sql")).execute(dataSource);
            log.info("Spring Batch 메타데이터 테이블 생성 완료");
        }
        new JdbcTemplate(dataSource).execute("""
                CREATE TABLE IF NOT EXISTS attraction_enrich_log (
                    attraction_no  INT PRIMARY KEY,
                    image_found    TINYINT(1) NOT NULL DEFAULT 0,
                    overview_found TINYINT(1) NOT NULL DEFAULT 0,
                    checked_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
                    CONSTRAINT fk_enrich_attr FOREIGN KEY (attraction_no) REFERENCES attractions (no) ON DELETE CASCADE
                ) COMMENT='관광지 보강 배치 확인 기록'""");
    }

    private boolean tableExists(String name) throws Exception {
        try (Connection con = dataSource.getConnection()) {
            for (String n : new String[] { name, name.toLowerCase() }) {
                try (ResultSet rs = con.getMetaData().getTables(con.getCatalog(), null, n, new String[] { "TABLE" })) {
                    if (rs.next()) return true;
                }
            }
        }
        return false;
    }
}
