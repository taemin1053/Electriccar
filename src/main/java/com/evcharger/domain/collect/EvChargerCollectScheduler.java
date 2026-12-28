package com.evcharger.domain.collect;

import com.evcharger.global.config.EvApiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
@ConditionalOnProperty(prefix = "ev.api.scheduler", name = "enabled", havingValue = "true", matchIfMissing = true)
public class EvChargerCollectScheduler {

    private static final String DEFAULT_SEOUL_ZCODE = "11";
    private static final int DEFAULT_PERIOD_MINUTES = 5;

    private final EvChargerCollectService collectService;
    private final EvApiProperties evApiProperties;

    @Scheduled(cron = "0 */3 * * * *", zone = "Asia/Seoul")
    public void collectStatusScheduled() {
        String zcode = resolveZcode();
        int periodMinutes = evApiProperties.getPeriodMinutes() > 0
                ? evApiProperties.getPeriodMinutes()
                : DEFAULT_PERIOD_MINUTES;

        try {
            collectService.collectChargerStatus(zcode, periodMinutes);
        } catch (Exception e) {
            log.error("충전기 실시간 상태(STATUS) 스케줄 수집 실패 (zcode={}, period={}분)",
                    zcode, periodMinutes, e);
        }
    }

    @Scheduled(cron = "0 0 3 * * *", zone = "Asia/Seoul")
    public void collectInfoScheduled() {
        String zcode = resolveZcode();
        List<String> targetZscodes = evApiProperties.getTargetZscodes();

        if (targetZscodes == null || targetZscodes.isEmpty()) {
            executeInfoCollectSafely(zcode, null);
            return;
        }

        boolean collectedAnyZscode = false;
        for (String zscode : targetZscodes) {
            if (zscode == null || zscode.isBlank()) {
                continue;
            }
            collectedAnyZscode = true;
            executeInfoCollectSafely(zcode, zscode.trim());
        }

        if (!collectedAnyZscode) {
            executeInfoCollectSafely(zcode, null);
        }
    }

    private void executeInfoCollectSafely(String zcode, String zscode) {
        try {
            collectService.collectChargerInfo(zcode, zscode);
        } catch (Exception e) {
            log.error("충전기 마스터 정보(INFO) 스케줄 수집 실패 (zcode={}, zscode={})", zcode, zscode, e);
        }
    }

    private String resolveZcode() {
        String configuredZcode = evApiProperties.getZcode();
        return (configuredZcode != null && !configuredZcode.isBlank())
                ? configuredZcode.trim()
                : DEFAULT_SEOUL_ZCODE;
    }
}
