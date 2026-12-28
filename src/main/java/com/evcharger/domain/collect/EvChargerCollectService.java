package com.evcharger.domain.collect;

import com.evcharger.domain.charger.Charger;
import com.evcharger.domain.charger.ChargerRepository;
import com.evcharger.domain.charger.ChargerStatusHistory;
import com.evcharger.domain.charger.ChargerStatusHistoryRepository;
import com.evcharger.domain.station.Station;
import com.evcharger.domain.station.StationRepository;
import com.evcharger.global.config.EvFaultProperties;
import com.evcharger.infra.evapi.ChargerInfoItem;
import com.evcharger.infra.evapi.ChargerStatusItem;
import com.evcharger.infra.evapi.EvApiDateTimeParser;
import com.evcharger.infra.evapi.EvChargerApiClient;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
@RequiredArgsConstructor
@Slf4j
public class EvChargerCollectService {

    private final EvChargerApiClient apiClient;
    private final StationRepository stationRepository;
    private final ChargerRepository chargerRepository;
    private final ChargerStatusHistoryRepository chargerStatusHistoryRepository;
    private final CollectLogService collectLogService;
    private final EvFaultProperties evFaultProperties;

    @Transactional
    public int collectChargerInfo(String zcode, String zscode) {
        LocalDateTime startedAt = LocalDateTime.now();
        long startNanos = System.nanoTime();
        int fetchedCount = 0;
        int savedCount = 0;

        try {
            List<ChargerInfoItem> items = apiClient.fetchAllChargerInfo(zcode, zscode);
            if (items == null) {
                items = List.of();
            }
            fetchedCount = items.size();

            Map<String, Station> stationCache = new HashMap<>();
            Map<String, Charger> chargerCache = new HashMap<>();
            Set<String> processedChargerKeys = new HashSet<>();

            for (ChargerInfoItem item : items) {
                if (item == null || isBlank(item.getStatId()) || isBlank(item.getChgerId())) {
                    continue;
                }

                String statId = item.getStatId().trim();
                String chgerId = item.getChgerId().trim();
                String chargerKey = statId + ":" + chgerId;

                Station station = upsertStation(stationCache, statId, item);
                Charger charger = upsertCharger(chargerCache, chargerKey, station, statId, chgerId, item);

                applyInitialOrNewerInfoStatus(charger, item);
                processedChargerKeys.add(chargerKey);
            }

            savedCount = processedChargerKeys.size();

            LocalDateTime finishedAt = LocalDateTime.now();
            long elapsedMs = elapsedMillis(startNanos);
            collectLogService.saveSuccess(
                    CollectApiType.INFO,
                    zcode,
                    null,
                    fetchedCount,
                    savedCount,
                    elapsedMs,
                    startedAt,
                    finishedAt
            );

            log.info("충전기 마스터 정보(INFO) 수집 완료 - zcode={}, zscode={}, fetched={}, saved={}, elapsedMs={}ms",
                    zcode, zscode, fetchedCount, savedCount, elapsedMs);
            return savedCount;
        } catch (Exception e) {
            LocalDateTime finishedAt = LocalDateTime.now();
            long elapsedMs = elapsedMillis(startNanos);
            try {
                collectLogService.saveFailure(
                        CollectApiType.INFO,
                        zcode,
                        null,
                        fetchedCount,
                        savedCount,
                        elapsedMs,
                        e.getMessage(),
                        startedAt,
                        finishedAt
                );
            } catch (Exception logEx) {
                log.error("충전기 마스터 정보(INFO) 실패 로그 저장 중 2차 오류 발생 (zcode={}, zscode={})",
                        zcode, zscode, logEx);
            }
            throw e;
        }
    }

    @Transactional
    public int collectChargerStatus(String zcode, int periodMinutes) {
        LocalDateTime startedAt = LocalDateTime.now();
        long startNanos = System.nanoTime();
        int fetchedCount = 0;
        int savedCount = 0;
        int skippedDuplicateCount = 0;
        int skippedUnregisteredCount = 0;

        try {
            List<ChargerStatusItem> items = apiClient.fetchAllChargerStatus(periodMinutes, zcode);
            if (items == null) {
                items = List.of();
            }
            fetchedCount = items.size();

            List<ParsedStatusItem> validItems = new ArrayList<>(fetchedCount);
            for (ChargerStatusItem item : items) {
                if (item == null || isBlank(item.getStatId()) || isBlank(item.getChgerId())) {
                    continue;
                }
                LocalDateTime statUpdDt = EvApiDateTimeParser.parse(item.getStatUpdDt());
                if (statUpdDt == null) {
                    continue;
                }
                validItems.add(new ParsedStatusItem(
                        item,
                        item.getStatId().trim(),
                        item.getChgerId().trim(),
                        statUpdDt
                ));
            }

            validItems.sort(Comparator.comparing(ParsedStatusItem::statUpdDt));

            Set<String> seenInBatch = new HashSet<>();

            for (ParsedStatusItem parsed : validItems) {
                Optional<Charger> chargerOpt =
                        chargerRepository.findByStatIdAndChgerId(parsed.statId(), parsed.chgerId());
                if (chargerOpt.isEmpty()) {
                    skippedUnregisteredCount++;
                    continue;
                }

                Charger charger = chargerOpt.get();
                LocalDateTime statUpdDt = parsed.statUpdDt();
                String batchKey = buildBatchDeduplicationKey(charger, parsed.statId(), parsed.chgerId(), statUpdDt);

                if (seenInBatch.contains(batchKey)
                        || chargerStatusHistoryRepository.existsByChargerIdAndStatUpdDt(charger.getId(), statUpdDt)) {
                    skippedDuplicateCount++;
                    continue;
                }
                seenInBatch.add(batchKey);

                Integer prevStat = (charger.getStatUpdDt() != null) ? charger.getCurrentStat() : null;

                ChargerStatusItem item = parsed.item();
                int newStat = item.getStatCode();
                LocalDateTime lastTsdt = EvApiDateTimeParser.parse(item.getLastTsdt());
                LocalDateTime lastTedt = EvApiDateTimeParser.parse(item.getLastTedt());
                LocalDateTime nowTsdt = EvApiDateTimeParser.parse(item.getNowTsdt());

                chargerStatusHistoryRepository.save(
                        ChargerStatusHistory.of(charger, prevStat, newStat, statUpdDt, nowTsdt)
                );

                if (charger.getStatUpdDt() == null || !statUpdDt.isBefore(charger.getStatUpdDt())) {
                    charger.applyStatus(
                            newStat,
                            statUpdDt,
                            lastTsdt,
                            lastTedt,
                            nowTsdt,
                            evFaultProperties.getCommErrorThresholdHours()
                    );
                }

                savedCount++;
            }

            log.info(
                    "충전기 실시간 상태(STATUS) 수집 완료 - zcode={}, period={}분, fetched={}, saved={}, skippedDuplicate={}, skippedUnregistered={}",
                    zcode,
                    periodMinutes,
                    fetchedCount,
                    savedCount,
                    skippedDuplicateCount,
                    skippedUnregisteredCount
            );

            LocalDateTime finishedAt = LocalDateTime.now();
            long elapsedMs = elapsedMillis(startNanos);
            collectLogService.saveSuccess(
                    CollectApiType.STATUS,
                    zcode,
                    periodMinutes,
                    fetchedCount,
                    savedCount,
                    elapsedMs,
                    startedAt,
                    finishedAt
            );
            return savedCount;
        } catch (Exception e) {
            LocalDateTime finishedAt = LocalDateTime.now();
            long elapsedMs = elapsedMillis(startNanos);
            try {
                collectLogService.saveFailure(
                        CollectApiType.STATUS,
                        zcode,
                        periodMinutes,
                        fetchedCount,
                        savedCount,
                        elapsedMs,
                        e.getMessage(),
                        startedAt,
                        finishedAt
                );
            } catch (Exception logEx) {
                log.error("충전기 실시간 상태(STATUS) 실패 로그 저장 중 2차 오류 발생 (zcode={}, periodMinutes={})",
                        zcode, periodMinutes, logEx);
            }
            throw e;
        }
    }

    private Station upsertStation(Map<String, Station> stationCache, String statId, ChargerInfoItem item) {
        Station station = stationCache.get(statId);
        if (station == null) {
            station = stationRepository.findByStatId(statId).orElse(null);
        }

        String stationName = !isBlank(item.getStatNm()) ? item.getStatNm().trim() : statId;
        BigDecimal lat = ChargerInfoItem.toBigDecimalOrNull(item.getLat());
        BigDecimal lng = ChargerInfoItem.toBigDecimalOrNull(item.getLng());

        if (station != null) {
            station.updateInfo(
                    item.getBusiId(),
                    stationName,
                    item.getAddr(),
                    lat,
                    lng,
                    item.getZcode(),
                    item.getZscode(),
                    item.getKind(),
                    item.getKindDetail(),
                    item.getUseTime(),
                    item.getParkingFree()
            );
        } else {
            station = stationRepository.save(Station.create(
                    statId,
                    item.getBusiId(),
                    stationName,
                    item.getAddr(),
                    lat,
                    lng,
                    item.getZcode(),
                    item.getZscode(),
                    item.getKind(),
                    item.getKindDetail(),
                    item.getUseTime(),
                    item.getParkingFree()
            ));
        }

        stationCache.put(statId, station);
        return station;
    }

    private Charger upsertCharger(
            Map<String, Charger> chargerCache,
            String chargerKey,
            Station station,
            String statId,
            String chgerId,
            ChargerInfoItem item
    ) {
        Charger charger = chargerCache.get(chargerKey);
        if (charger == null) {
            charger = chargerRepository.findByStatIdAndChgerId(statId, chgerId).orElse(null);
        }

        BigDecimal outputKw = ChargerInfoItem.toBigDecimalOrNull(item.getOutput());

        if (charger != null) {
            charger.updateSpec(item.getChgerType(), outputKw, item.getMethod());
        } else {
            charger = chargerRepository.save(Charger.create(
                    station,
                    statId,
                    chgerId,
                    item.getChgerType(),
                    outputKw,
                    item.getMethod()
            ));
        }

        chargerCache.put(chargerKey, charger);
        return charger;
    }

    private void applyInitialOrNewerInfoStatus(Charger charger, ChargerInfoItem item) {
        Integer itemStat = ChargerInfoItem.toIntOrNull(item.getStat());
        if (itemStat == null) {
            return;
        }

        LocalDateTime itemStatUpdDt = EvApiDateTimeParser.parse(item.getStatUpdDt());
        LocalDateTime lastTsdt = EvApiDateTimeParser.parse(item.getLastTsdt());
        LocalDateTime lastTedt = EvApiDateTimeParser.parse(item.getLastTedt());
        LocalDateTime nowTsdt = EvApiDateTimeParser.parse(item.getNowTsdt());

        if (itemStatUpdDt != null) {
            if (charger.getStatUpdDt() == null || !itemStatUpdDt.isBefore(charger.getStatUpdDt())) {
                charger.applyStatus(
                        itemStat,
                        itemStatUpdDt,
                        lastTsdt,
                        lastTedt,
                        nowTsdt,
                        evFaultProperties.getCommErrorThresholdHours()
                );
            }
        } else {

            if (charger.getStatUpdDt() == null) {
                charger.applyStatus(
                        itemStat,
                        null,
                        lastTsdt,
                        lastTedt,
                        nowTsdt,
                        evFaultProperties.getCommErrorThresholdHours()
                );
            }
        }
    }

    private String buildBatchDeduplicationKey(
            Charger charger,
            String statId,
            String chgerId,
            LocalDateTime statUpdDt
    ) {
        String chargerIdentifier = (charger.getId() != null)
                ? String.valueOf(charger.getId())
                : (statId + ":" + chgerId);
        return chargerIdentifier + ":" + statUpdDt;
    }

    private long elapsedMillis(long startNanos) {
        return Math.max(0L, (System.nanoTime() - startNanos) / 1_000_000L);
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }

    private record ParsedStatusItem(
            ChargerStatusItem item,
            String statId,
            String chgerId,
            LocalDateTime statUpdDt
    ) {
    }
}
