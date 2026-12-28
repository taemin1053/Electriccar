package com.evcharger.infra.evapi;

import com.evcharger.global.config.EvApiProperties;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.util.UriComponentsBuilder;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class EvChargerApiClient {

    private static final int MAX_ERROR_XML_SNIPPET_LENGTH = 300;

    private final RestClient evApiRestClient;
    private final EvApiProperties properties;
    private final EvApiXmlParser xmlParser;

    public EvApiResponse<ChargerStatusItem> fetchChargerStatus(
            int pageNo,
            int numOfRows,
            int periodMinutes,
            String zcode
    ) {
        String serviceKey = safeServiceKey();
        boolean isAlreadyEncoded = serviceKey.contains("%");

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(properties.getBaseUrl())
                .path("/getChargerStatus")
                .queryParam("serviceKey", serviceKey)
                .queryParam("pageNo", pageNo)
                .queryParam("numOfRows", numOfRows)
                .queryParam("period", periodMinutes)
                .queryParam("dataType", properties.getDataType());

        if (zcode != null && !zcode.isBlank()) {
            builder.queryParam("zcode", zcode);
        }

        URI uri = builder.build(isAlreadyEncoded).toUri();

        String xml = executeGetForUtf8Xml(uri);
        EvApiResponse<ChargerStatusItem> response = xmlParser.parseChargerStatus(xml);
        validateResponse(response, xml);
        return response;
    }

    public EvApiResponse<ChargerInfoItem> fetchChargerInfo(
            int pageNo,
            int numOfRows,
            String zcode,
            String zscode
    ) {
        String serviceKey = safeServiceKey();
        boolean isAlreadyEncoded = serviceKey.contains("%");

        UriComponentsBuilder builder = UriComponentsBuilder.fromUriString(properties.getBaseUrl())
                .path("/getChargerInfo")
                .queryParam("serviceKey", serviceKey)
                .queryParam("pageNo", pageNo)
                .queryParam("numOfRows", numOfRows)
                .queryParam("dataType", properties.getDataType());

        if (zcode != null && !zcode.isBlank()) {
            builder.queryParam("zcode", zcode);
        }
        if (zscode != null && !zscode.isBlank()) {
            builder.queryParam("zscode", zscode);
        }

        URI uri = builder.build(isAlreadyEncoded).toUri();

        String xml = executeGetForUtf8Xml(uri);
        EvApiResponse<ChargerInfoItem> response = xmlParser.parseChargerInfo(xml);
        validateResponse(response, xml);
        return response;
    }

    public List<ChargerStatusItem> fetchAllChargerStatus(int periodMinutes, String zcode) {
        int requestedRows = properties.getNumOfRows() > 0 ? properties.getNumOfRows() : 9999;

        EvApiResponse<ChargerStatusItem> firstPage = fetchChargerStatus(1, requestedRows, periodMinutes, zcode);
        List<ChargerStatusItem> firstItems = firstPage.getItemList();
        int totalCount = firstPage.getTotalCount();

        if (totalCount <= 0 || firstItems.isEmpty()) {
            return new ArrayList<>(firstItems);
        }

        List<ChargerStatusItem> allItems = new ArrayList<>(firstItems);
        int effectiveRows = firstPage.getNumOfRows() > 0 ? firstPage.getNumOfRows() : requestedRows;
        int totalPages = (int) (((long) totalCount + effectiveRows - 1) / effectiveRows);

        log.debug("getChargerStatus 페이지네이션 시작 (zcode={}, period={}분, totalCount={}, effectiveRows={}, totalPages={})",
                zcode, periodMinutes, totalCount, effectiveRows, totalPages);

        for (int pageNo = 2; pageNo <= totalPages; pageNo++) {
            EvApiResponse<ChargerStatusItem> pageResponse =
                    fetchChargerStatus(pageNo, effectiveRows, periodMinutes, zcode);
            List<ChargerStatusItem> pageItems = pageResponse.getItemList();
            if (pageItems.isEmpty()) {
                break;
            }
            allItems.addAll(pageItems);
        }

        return allItems;
    }

    public List<ChargerInfoItem> fetchAllChargerInfo(String zcode, String zscode) {
        int requestedRows = properties.getNumOfRows() > 0 ? properties.getNumOfRows() : 9999;

        EvApiResponse<ChargerInfoItem> firstPage = fetchChargerInfo(1, requestedRows, zcode, zscode);
        List<ChargerInfoItem> firstItems = firstPage.getItemList();
        int totalCount = firstPage.getTotalCount();

        if (totalCount <= 0 || firstItems.isEmpty()) {
            return new ArrayList<>(firstItems);
        }

        List<ChargerInfoItem> allItems = new ArrayList<>(firstItems);
        int effectiveRows = firstPage.getNumOfRows() > 0 ? firstPage.getNumOfRows() : requestedRows;
        int totalPages = (int) (((long) totalCount + effectiveRows - 1) / effectiveRows);

        log.debug("getChargerInfo 페이지네이션 시작 (zcode={}, zscode={}, totalCount={}, effectiveRows={}, totalPages={})",
                zcode, zscode, totalCount, effectiveRows, totalPages);

        for (int pageNo = 2; pageNo <= totalPages; pageNo++) {
            EvApiResponse<ChargerInfoItem> pageResponse =
                    fetchChargerInfo(pageNo, effectiveRows, zcode, zscode);
            List<ChargerInfoItem> pageItems = pageResponse.getItemList();
            if (pageItems.isEmpty()) {
                break;
            }
            allItems.addAll(pageItems);
        }

        return allItems;
    }

    private String executeGetForUtf8Xml(URI uri) {
        byte[] bodyBytes;
        try {
            bodyBytes = evApiRestClient.get()
                    .uri(uri)
                    .retrieve()
                    .body(byte[].class);
        } catch (RestClientException e) {
            throw new EvApiException("공공데이터 EV API 통신 중 오류가 발생했습니다: " + e.getMessage(), e);
        }

        if (bodyBytes == null || bodyBytes.length == 0) {
            throw new EvApiException("공공데이터 EV API로부터 빈 응답을 수신했습니다.");
        }

        return new String(bodyBytes, StandardCharsets.UTF_8);
    }

    private void validateResponse(EvApiResponse<?> response, String rawXml) {
        if (response == null || response.getHeader() == null) {
            String snippet = abbreviateXml(rawXml);
            throw new EvApiException("공공데이터 EV API 게이트웨이/형식 오류 응답을 수신했습니다: " + snippet);
        }
        if (!response.isSuccess()) {
            throw new EvApiException(response.getResultCode(), response.getResultMsg());
        }
    }

    private String safeServiceKey() {
        return properties.getServiceKey() != null ? properties.getServiceKey() : "";
    }

    private String abbreviateXml(String rawXml) {
        if (rawXml == null) {
            return "";
        }
        String normalized = rawXml.replaceAll("\\s+", " ").trim();
        if (normalized.length() <= MAX_ERROR_XML_SNIPPET_LENGTH) {
            return normalized;
        }
        return normalized.substring(0, MAX_ERROR_XML_SNIPPET_LENGTH) + "...";
    }
}
