package com.evcharger.domain.charger;

import com.evcharger.domain.station.Station;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

class ChargerFaultTest {

    private static final long THRESHOLD_HOURS = 48L;

    private Charger createSeoulCharger() {
        Station station = Station.create(
                "ME110001",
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
        );
        return Charger.create(
                station,
                "ME110001",
                "01",
                "06",
                new BigDecimal("100.00"),
                "단독"
        );
    }

    @ParameterizedTest
    @ValueSource(ints = {4, 5})
    @DisplayName("운영중지(stat=4) 또는 점검중(stat=5) 수신 시 경과 시간과 무관하게 즉시 faultSuspected=true, commErrorSince=null이 된다")
    void applyStatus_immediateFault_setsFaultSuspectedAndClearsCommErrorSince(int faultStat) {

        Charger charger = createSeoulCharger();
        LocalDateTime commStart = LocalDateTime.of(2026, 12, 26, 10, 0, 0);
        charger.applyStatus(1, commStart, null, null, null, THRESHOLD_HOURS, commStart);
        assertThat(charger.getCommErrorSince()).isEqualTo(commStart);
        assertThat(charger.isFaultSuspected()).isFalse();

        LocalDateTime faultTime = commStart.plusHours(1);
        charger.applyStatus(faultStat, faultTime, null, null, null, THRESHOLD_HOURS, faultTime);

        assertThat(charger.getCurrentStat()).isEqualTo(faultStat);
        assertThat(charger.isFaultSuspected()).isTrue();
        assertThat(charger.getCommErrorSince()).isNull();
    }

    @Test
    @DisplayName("통신이상(stat=1)은 47시간 경과 시 false를 유지하고 48시간 경과 시점에 true로 전환된다")
    void applyStatus_commError_threshold47hFalseAnd48hTrue() {

        Charger charger = createSeoulCharger();
        LocalDateTime t0 = LocalDateTime.of(2026, 12, 26, 9, 0, 0);

        charger.applyStatus(1, t0, null, null, null, THRESHOLD_HOURS, t0);
        assertThat(charger.getCurrentStat()).isEqualTo(1);
        assertThat(charger.getCommErrorSince()).isEqualTo(t0);
        assertThat(charger.isFaultSuspected()).isFalse();

        LocalDateTime t47 = t0.plusHours(47);
        charger.applyStatus(1, t47, null, null, null, THRESHOLD_HOURS, t47);
        assertThat(charger.getCommErrorSince()).isEqualTo(t0);
        assertThat(charger.isFaultSuspected()).isFalse();

        LocalDateTime t48 = t0.plusHours(48);
        charger.applyStatus(1, t48, null, null, null, THRESHOLD_HOURS, t48);
        assertThat(charger.getCommErrorSince()).isEqualTo(t0);
        assertThat(charger.isFaultSuspected()).isTrue();
    }

    @ParameterizedTest
    @ValueSource(ints = {2, 3})
    @DisplayName("정상 상태(stat=2 충전대기, stat=3 충전중)로 복귀하면 commErrorSince와 faultSuspected가 모두 초기화된다")
    void applyStatus_normalStatus_resetsFaultState(int normalStat) {

        Charger charger = createSeoulCharger();
        LocalDateTime t0 = LocalDateTime.of(2026, 12, 25, 9, 0, 0);

        charger.applyStatus(1, t0, null, null, null, THRESHOLD_HOURS, t0);
        charger.applyStatus(1, t0.plusHours(48), null, null, null, THRESHOLD_HOURS, t0.plusHours(48));
        assertThat(charger.isFaultSuspected()).isTrue();
        assertThat(charger.getCommErrorSince()).isEqualTo(t0);

        LocalDateTime recoveredAt = t0.plusHours(49);
        LocalDateTime nowTsdt = (normalStat == 3) ? recoveredAt : null;
        charger.applyStatus(normalStat, recoveredAt, null, null, nowTsdt, THRESHOLD_HOURS, recoveredAt);

        assertThat(charger.getCurrentStat()).isEqualTo(normalStat);
        assertThat(charger.isFaultSuspected()).isFalse();
        assertThat(charger.getCommErrorSince()).isNull();
    }
}
