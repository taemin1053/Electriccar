package com.evcharger.infra.evapi;

import com.fasterxml.jackson.annotation.JsonSetter;
import com.fasterxml.jackson.annotation.Nulls;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlElementWrapper;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlProperty;
import com.fasterxml.jackson.dataformat.xml.annotation.JacksonXmlRootElement;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@JacksonXmlRootElement(localName = "response")
public class EvApiResponse<T> {

    @JacksonXmlProperty(localName = "header")
    private Header header;

    @JacksonXmlProperty(localName = "body")
    private Body<T> body;

    public boolean isSuccess() {
        return header != null && "00".equals(header.getResultCode());
    }

    public List<T> getItemList() {
        if (body == null || body.getItems() == null) {
            return List.of();
        }
        return body.getItems();
    }

    public int getTotalCount() {
        return header != null ? header.getTotalCount() : 0;
    }

    public int getPageNo() {
        return header != null ? header.getPageNo() : 0;
    }

    public int getNumOfRows() {
        return header != null ? header.getNumOfRows() : 0;
    }

    public String getResultCode() {
        return header != null ? header.getResultCode() : null;
    }

    public String getResultMsg() {
        return header != null ? header.getResultMsg() : null;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Header {

        @JacksonXmlProperty(localName = "resultCode")
        private String resultCode;

        @JacksonXmlProperty(localName = "resultMsg")
        private String resultMsg;

        @JacksonXmlProperty(localName = "totalCount")
        private int totalCount;

        @JacksonXmlProperty(localName = "pageNo")
        private int pageNo;

        @JacksonXmlProperty(localName = "numOfRows")
        private int numOfRows;
    }

    @Getter
    @Setter
    @NoArgsConstructor
    public static class Body<T> {

        @JacksonXmlElementWrapper(localName = "items")
        @JacksonXmlProperty(localName = "item")
        @JsonSetter(nulls = Nulls.AS_EMPTY)
        private List<T> items = new ArrayList<>();
    }
}
