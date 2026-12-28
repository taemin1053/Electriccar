package com.evcharger.domain.collect;

import com.evcharger.domain.charger.Charger;
import com.evcharger.domain.charger.ChargerRepository;
import com.evcharger.domain.charger.ChargerStatusHistory;
import com.evcharger.domain.charger.ChargerStatusHistoryRepository;
import com.evcharger.domain.station.Station;
import com.evcharger.domain.station.StationRepository;
import com.evcharger.global.config.EvFaultProperties;
import com.evcharger.infra.evapi.ChargerStatusItem;
import com.evcharger.infra.evapi.EvApiException;
import com.evcharger.infra.evapi.EvChargerApiClient;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.lang.reflect.Method;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class EvChargerCollectServiceTest {

    private static final String SEOUL_ZCODE = "11";
    private static final int PERIOD_MINUTES = 5;

    @Mock
    private EvChargerApiClient apiClient;

    @Mock
    private StationRepository stationRepository;

    @Mock
    private ChargerRepository chargerRepository;

    @Mock
    private ChargerStatusHistoryRepository historyRepository;

    @Mock
    private CollectLogService collectLogService;

    @Spy
    private EvFaultProperties faultProperties = new EvFaultProperties();

    @InjectMocks
    private EvChargerCollectService collectService;

    private Charger createSeoulCharger(Long chargerId, int initialStat) {
        Station station = Station.create(
                "ME110001",
                "ME",
                "테헤란로 공영주차장 충전소",
                "서울특별시 강남구 테헤란로 123",
                new BigDecimal("37.4980950"),
                new BigDecimal("127.0276100"),
                SEOUL_ZCODE,
                "11680",
                "B0",
                "B001",
                "24시간 이용가능",
                "Y"
        );
        Charger charger = Charger.create(
                station,
                "ME110001",
                "01",
                "06",
                new BigDecimal("100.00"),
                "단독"
        );
        ReflectionTestUtils.setField(charger, "id", chargerId);
        if (initialStat != 0) {
            charger.applyStatus(
                    initialStat,
                    LocalDateTime.of(2026, 12, 28, 14, 0, 0),
                    null,
                    null,
                    null,
                    faultProperties.getCommErrorThresholdHours(),
                    LocalDateTime.of(2026, 12, 28, 14, 0, 0)
            );
        }
        return charger;
    }

    @Test
    @DisplayName("동일한 (charger_id, stat_upd_dt) 이력이 이미 존재하면 중복 저장하지 않고 savedCount=0을 반환한다")
    void collectChargerStatus_duplicateStatUpdDt_notSaved() {

        Charger charger = createSeoulCharger(10L, 2);
        LocalDateTime duplicatedTime = LocalDateTime.of(2026, 12, 28, 14, 0, 0);
        ChargerStatusItem item = ChargerStatusItem.builder()
                .busiId("ME")
                .statId("ME110001")
                .chgerId("01")
                .stat("2")
                .statUpdDt("20261228140000")
                .nowTsdt("")
                .build();

        when(apiClient.fetchAllChargerStatus(PERIOD_MINUTES, SEOUL_ZCODE)).thenReturn(List.of(item));
        when(chargerRepository.findByStatIdAndChgerId("ME110001", "01")).thenReturn(Optional.of(charger));
        when(historyRepository.existsByChargerIdAndStatUpdDt(10L, duplicatedTime)).thenReturn(true);

        int savedCount = collectService.collectChargerStatus(SEOUL_ZCODE, PERIOD_MINUTES);

        assertThat(savedCount).isZero();
        verify(historyRepository, never()).save(any(ChargerStatusHistory.class));
        verify(collectLogService).saveSuccess(
                eq(CollectApiType.STATUS),
                eq(SEOUL_ZCODE),
                eq(PERIOD_MINUTES),
                eq(1),
                eq(0),
                anyLong(),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        );
    }

    @Test
    @DisplayName("충전기 상태가 변경(2->3)되면 prev_stat=2, stat=3으로 이력을 저장하고 충전기 최신 상태를 갱신한다")
    void collectChargerStatus_statusChanged_recordsPrevStatAndUpdatesCharger() {

        Charger charger = createSeoulCharger(10L, 2);
        LocalDateTime changedTime = LocalDateTime.of(2026, 12, 28, 14, 10, 0);
        ChargerStatusItem item = ChargerStatusItem.builder()
                .busiId("ME")
                .statId("ME110001")
                .chgerId("01")
                .stat("3")
                .statUpdDt("20261228141000")
                .nowTsdt("20261228141000")
                .build();

        when(apiClient.fetchAllChargerStatus(PERIOD_MINUTES, SEOUL_ZCODE)).thenReturn(List.of(item));
        when(chargerRepository.findByStatIdAndChgerId("ME110001", "01")).thenReturn(Optional.of(charger));
        when(historyRepository.existsByChargerIdAndStatUpdDt(10L, changedTime)).thenReturn(false);

        int savedCount = collectService.collectChargerStatus(SEOUL_ZCODE, PERIOD_MINUTES);

        assertThat(savedCount).isEqualTo(1);
        ArgumentCaptor<ChargerStatusHistory> historyCaptor = ArgumentCaptor.forClass(ChargerStatusHistory.class);
        verify(historyRepository).save(historyCaptor.capture());

        ChargerStatusHistory savedHistory = historyCaptor.getValue();
        assertThat(savedHistory.getCharger()).isSameAs(charger);
        assertThat(savedHistory.getPrevStat()).isEqualTo(2);
        assertThat(savedHistory.getStat()).isEqualTo(3);
        assertThat(savedHistory.getStatUpdDt()).isEqualTo(changedTime);
        assertThat(savedHistory.getNowTsdt()).isEqualTo(changedTime);

        assertThat(charger.getCurrentStat()).isEqualTo(3);
        assertThat(charger.getStatUpdDt()).isEqualTo(changedTime);
        assertThat(charger.isFaultSuspected()).isFalse();

        verify(collectLogService).saveSuccess(
                eq(CollectApiType.STATUS),
                eq(SEOUL_ZCODE),
                eq(PERIOD_MINUTES),
                eq(1),
                eq(1),
                anyLong(),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        );
    }

    @Test
    @DisplayName("마스터 정보(getChargerInfo)에 등록되지 않은 충전기 상태는 예외 없이 안전하게 스킵한다")
    void collectChargerStatus_unregisteredCharger_skippedGracefully() {

        ChargerStatusItem unregistered = ChargerStatusItem.builder()
                .busiId("ME")
                .statId("ME119999")
                .chgerId("01")
                .stat("2")
                .statUpdDt("20261228141500")
                .nowTsdt("")
                .build();

        when(apiClient.fetchAllChargerStatus(PERIOD_MINUTES, SEOUL_ZCODE)).thenReturn(List.of(unregistered));
        when(chargerRepository.findByStatIdAndChgerId("ME119999", "01")).thenReturn(Optional.empty());

        int savedCount = collectService.collectChargerStatus(SEOUL_ZCODE, PERIOD_MINUTES);

        assertThat(savedCount).isZero();
        verify(historyRepository, never()).save(any(ChargerStatusHistory.class));
        verify(collectLogService).saveSuccess(
                eq(CollectApiType.STATUS),
                eq(SEOUL_ZCODE),
                eq(PERIOD_MINUTES),
                eq(1),
                eq(0),
                anyLong(),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        );
    }

    @Test
    @DisplayName("외부 API 호출 중 EvApiException이 발생하면 실패 로그(success=false)를 기록하고 예외를 전파한다")
    void collectChargerStatus_evApiException_recordsFailureLogAndRethrows() {

        EvApiException apiException = new EvApiException("30", "SERVICE KEY IS NOT REGISTERED ERROR.");
        when(apiClient.fetchAllChargerStatus(PERIOD_MINUTES, SEOUL_ZCODE)).thenThrow(apiException);

        assertThatThrownBy(() -> collectService.collectChargerStatus(SEOUL_ZCODE, PERIOD_MINUTES))
                .isSameAs(apiException);

        verify(collectLogService).saveFailure(
                eq(CollectApiType.STATUS),
                eq(SEOUL_ZCODE),
                eq(PERIOD_MINUTES),
                eq(0),
                eq(0),
                anyLong(),
                eq(apiException.getMessage()),
                any(LocalDateTime.class),
                any(LocalDateTime.class)
        );
        verify(collectLogService, never()).saveSuccess(
                any(), any(), any(), anyInt(), anyInt(), anyLong(), any(), any()
        );
    }

    @Test
    @DisplayName("CollectLogService의 saveSuccess와 saveFailure는 REQUIRES_NEW 전파 속성으로 선언되어 있다")
    void collectLogService_methodsHaveRequiresNewPropagation() throws NoSuchMethodException {

        Method saveSuccessMethod = CollectLogService.class.getMethod(
                "saveSuccess",
                CollectApiType.class,
                String.class,
                Integer.class,
                int.class,
                int.class,
                long.class,
                LocalDateTime.class,
                LocalDateTime.class
        );
        Method saveFailureMethod = CollectLogService.class.getMethod(
                "saveFailure",
                CollectApiType.class,
                String.class,
                Integer.class,
                int.class,
                int.class,
                long.class,
                String.class,
                LocalDateTime.class,
                LocalDateTime.class
        );

        Transactional successTx = saveSuccessMethod.getAnnotation(Transactional.class);
        Transactional failureTx = saveFailureMethod.getAnnotation(Transactional.class);

        assertThat(successTx).isNotNull();
        assertThat(successTx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
        assertThat(failureTx).isNotNull();
        assertThat(failureTx.propagation()).isEqualTo(Propagation.REQUIRES_NEW);
    }
}
