package com.evcharger.domain.charger;

import com.evcharger.domain.collect.CollectApiType;
import com.evcharger.domain.collect.CollectLog;
import com.evcharger.domain.collect.CollectLogRepository;
import com.evcharger.domain.station.Station;
import com.evcharger.domain.station.StationRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.jdbc.AutoConfigureTestDatabase;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.MySQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.MountableFile;

import java.math.BigDecimal;
import java.nio.file.Paths;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Testcontainers
class ChargerStatusHistoryRepositoryTest {

    @Container
    static final MySQLContainer<?> mysql = new MySQLContainer<>("mysql:8.4")
            .withCopyFileToContainer(
                    MountableFile.forHostPath(Paths.get("docs/schema.sql")),
                    "/docker-entrypoint-initdb.d/01-schema.sql"
            )
            .withUrlParam("serverTimezone", "Asia/Seoul")
            .withUrlParam("characterEncoding", "UTF-8")
            .withEnv("TZ", "Asia/Seoul");

    @DynamicPropertySource
    static void registerDatasourceProperties(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", mysql::getJdbcUrl);
        registry.add("spring.datasource.username", mysql::getUsername);
        registry.add("spring.datasource.password", mysql::getPassword);
        registry.add("spring.jpa.hibernate.ddl-auto", () -> "validate");
    }

    @Autowired
    private StationRepository stationRepository;

    @Autowired
    private ChargerRepository chargerRepository;

    @Autowired
    private ChargerStatusHistoryRepository historyRepository;

    @Autowired
    private CollectLogRepository collectLogRepository;

    private Charger persistSeoulStationAndCharger(String statId, String chgerId) {
        Station station = stationRepository.saveAndFlush(Station.create(
                statId,
                "ME",
                "테헤란로 공영주차장 충전소",
                "서울특별시 강남구 테헤란로 123",
                new BigDecimal("37.4980950"),
                new BigDecimal("127.0276100"),
                "11",
                "11680",
                "B0",
                "B001",
                "24시간 이용가능",
                "Y"
        ));
        return chargerRepository.saveAndFlush(Charger.create(
                station,
                statId,
                chgerId,
                "06",
                new BigDecimal("100.00"),
                "단독"
        ));
    }

    @Test
    @DisplayName("docs/schema.sql 기반 MySQL 8.4 ddl-auto=validate 환경에서 서울특별시 엔티티 4종이 모두 정상 저장·조회된다")
    void schemaValidate_andPersistSeoulEntities_succeeds() {

        Charger charger = persistSeoulStationAndCharger("ME110001", "01");
        LocalDateTime statUpdDt = LocalDateTime.of(2026, 12, 28, 14, 30, 0);

        ChargerStatusHistory history = historyRepository.saveAndFlush(
                ChargerStatusHistory.of(charger, 2, 3, statUpdDt, statUpdDt)
        );
        CollectLog collectLog = collectLogRepository.saveAndFlush(
                CollectLog.success(
                        CollectApiType.STATUS,
                        "11",
                        5,
                        10,
                        1,
                        120L,
                        statUpdDt.minusSeconds(1),
                        statUpdDt
                )
        );

        assertThat(history.getId()).isNotNull();
        assertThat(history.getPrevStat()).isEqualTo(2);
        assertThat(history.getStat()).isEqualTo(3);
        assertThat(history.getCollectedAt()).isNotNull();
        assertThat(collectLog.getId()).isNotNull();
        assertThat(collectLog.getZcode()).isEqualTo("11");
        assertThat(collectLog.isSuccess()).isTrue();
    }

    @Test
    @DisplayName("동일한 (charger_id, stat_upd_dt) 상태 이력을 중복 저장하고 flush하면 uk_history_charger_upd 제약 위반 예외가 발생한다")
    void duplicateHistory_throwsDataIntegrityViolationExceptionOnFlush() {

        Charger charger = persistSeoulStationAndCharger("ME110002", "01");
        LocalDateTime statUpdDt = LocalDateTime.of(2026, 12, 28, 15, 0, 0);

        historyRepository.saveAndFlush(ChargerStatusHistory.of(charger, 2, 3, statUpdDt, statUpdDt));

        ChargerStatusHistory duplicate = ChargerStatusHistory.of(charger, 3, 2, statUpdDt, null);
        assertThatThrownBy(() -> historyRepository.saveAndFlush(duplicate))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("existsByChargerIdAndStatUpdDt는 이미 저장된 (charger_id, stat_upd_dt) 조합에 대해 true, 미존재 조합에 대해 false를 반환한다")
    void existsByChargerIdAndStatUpdDt_returnsExpectedBoolean() {

        Charger charger = persistSeoulStationAndCharger("ME110003", "01");
        LocalDateTime existingTime = LocalDateTime.of(2026, 12, 28, 15, 10, 0);
        LocalDateTime nonExistingTime = LocalDateTime.of(2026, 12, 28, 15, 15, 0);

        historyRepository.saveAndFlush(ChargerStatusHistory.of(charger, null, 2, existingTime, null));

        assertThat(historyRepository.existsByChargerIdAndStatUpdDt(charger.getId(), existingTime)).isTrue();
        assertThat(historyRepository.existsByChargerIdAndStatUpdDt(charger.getId(), nonExistingTime)).isFalse();
        assertThat(historyRepository.existsByChargerIdAndStatUpdDt(charger.getId() + 999L, existingTime)).isFalse();
    }
}
