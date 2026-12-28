package com.evcharger.infra.evapi;

import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;

@Slf4j
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ChargerInfoItem {

    @JacksonXmlProperty(localName = "statNm")
    private String statNm;

    @JacksonXmlProperty(localName = "statId")
    private String statId;

    @JacksonXmlProperty(localName = "chgerId")
    private String chgerId;

    @JacksonXmlProperty(localName = "chgerType")
    private String chgerType;

    @JacksonXmlProperty(localName = "addr")
    private String addr;

    @JacksonXmlProperty(localName = "lat")
    private String lat;

    @JacksonXmlProperty(localName = "lng")
    private String lng;

    @JacksonXmlProperty(localName = "useTime")
    private String useTime;

    @JacksonXmlProperty(localName = "busiId")
    private String busiId;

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

    @JacksonXmlProperty(localName = "output")
    private String output;

    @JacksonXmlProperty(localName = "method")
    private String method;

    @JacksonXmlProperty(localName = "zcode")
    private String zcode;

    @JacksonXmlProperty(localName = "zscode")
    private String zscode;

    @JacksonXmlProperty(localName = "kind")
    private String kind;

    @JacksonXmlProperty(localName = "kindDetail")
    private String kindDetail;

    @JacksonXmlProperty(localName = "parkingFree")
    private String parkingFree;

    public static BigDecimal toBigDecimalOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return new BigDecimal(trimmed);
        } catch (NumberFormatException e) {
            log.warn("공공데이터 EV API BigDecimal 변환 실패 (입력값: '{}')", trimmed);
            return null;
        }
    }

    public static Integer toIntOrNull(String raw) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String trimmed = raw.trim();
        try {
            return Integer.valueOf(trimmed);
        } catch (NumberFormatException e) {
            log.warn("공공데이터 EV API Integer 변환 실패 (입력값: '{}')", trimmed);
            return null;
        }
    }

    public static int toIntOrDefault(String raw, int defaultValue) {
        Integer parsed = toIntOrNull(raw);
        return parsed != null ? parsed : defaultValue;
    }
}
