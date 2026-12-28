package com.evcharger.infra.evapi;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

@Slf4j
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargerStatusItem {

    @JacksonXmlProperty(localName = "busiId")
    private String busiId;

    @JacksonXmlProperty(localName = "statId")
    private String statId;

    @JacksonXmlProperty(localName = "chgerId")
    private String chgerId;

    @JacksonXmlProperty(localName = "stat")
    private String stat;

    @JacksonXmlProperty(localName = "statUpdDt")
    private String statUpdDt;

    @JacksonXmlProperty(localName = "lastTsdt")
    private String lastTsdt;

    @JacksonXmlProperty(localName = "lastTedt")
    private String lastTedt;

    @JacksonXmlProperty(localName = "nowTsdt")
    private String nowTsdt;

    public static Integer toIntOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return Integer.valueOf(trimmed);
        } catch (NumberFormatException e) {
            log.warn("공공데이터 EV 상태 API Integer 변환 실패 (입력값: '{}')", trimmed);
            return null;
        }
    }

    public static int toIntOrDefault(String raw, int defaultValue) {
        Integer parsed = toIntOrNull(raw);
        return parsed != null ? parsed : defaultValue;
    }

    public int getStatCode() {
        return toIntOrDefault(this.stat, 0);
    }
}
