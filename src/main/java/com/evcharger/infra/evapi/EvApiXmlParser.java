package com.evcharger.infra.evapi;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.cfg.CoercionAction;
import com.fasterxml.jackson.databind.cfg.CoercionInputShape;
import com.fasterxml.jackson.databind.type.LogicalType;
import com.fasterxml.jackson.dataformat.xml.XmlMapper;
import com.fasterxml.jackson.dataformat.xml.deser.FromXmlParser;
import org.springframework.stereotype.Component;

@Component
public class EvApiXmlParser {

    private final XmlMapper xmlMapper;

    public EvApiXmlParser() {
        XmlMapper mapper = new XmlMapper();

        mapper.configure(FromXmlParser.Feature.EMPTY_ELEMENT_AS_NULL, true);

        mapper.configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);

        mapper.configure(DeserializationFeature.ACCEPT_EMPTY_STRING_AS_NULL_OBJECT, true);

        mapper.coercionConfigFor(LogicalType.Collection)
                .setAcceptBlankAsEmpty(Boolean.TRUE)
                .setCoercion(CoercionInputShape.EmptyString, CoercionAction.AsEmpty);
        this.xmlMapper = mapper;
    }

    public EvApiResponse<ChargerStatusItem> parseChargerStatus(String xml) {
        return parse(xml, ChargerStatusItem.class);
    }

    public EvApiResponse<ChargerInfoItem> parseChargerInfo(String xml) {
        return parse(xml, ChargerInfoItem.class);
    }

    private <T> EvApiResponse<T> parse(String xml, Class<T> itemType) {
        if (xml == null || xml.isBlank()) {
            throw new EvApiException("외부 EV API XML 응답 본문이 비어 있습니다.");
        }
        try {
            JavaType responseType = xmlMapper.getTypeFactory()
                    .constructParametricType(EvApiResponse.class, itemType);
            return xmlMapper.readValue(xml, responseType);
        } catch (JsonProcessingException e) {
            throw new EvApiException("외부 EV API XML 파싱에 실패했습니다: " + e.getMessage(), e);
        }
    }
}
