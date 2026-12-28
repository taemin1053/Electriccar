package com.evcharger.infra.evapi;

import lombok.extern.slf4j.Slf4j;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

@Slf4j
public final class EvApiDateTimeParser {

    private static final DateTimeFormatter EV_API_DATE_TIME_FORMATTER =
            DateTimeFormatter.ofPattern("yyyyMMddHHmmss");

    private EvApiDateTimeParser() {

    }

    public static LocalDateTime parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return LocalDateTime.parse(trimmed, EV_API_DATE_TIME_FORMATTER);
        } catch (DateTimeParseException e) {
            log.warn("공공데이터 EV API 날짜 문자열 파싱 실패 (기대 형식: yyyyMMddHHmmss, 입력값: '{}')", trimmed);
            return null;
        }
    }
}
