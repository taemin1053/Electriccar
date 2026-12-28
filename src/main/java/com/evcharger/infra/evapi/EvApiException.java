package com.evcharger.infra.evapi;

import lombok.Getter;

@Getter
public class EvApiException extends RuntimeException {

    private final String resultCode;

    private final String resultMsg;

    public EvApiException(String message) {
        super(message);
        this.resultCode = null;
        this.resultMsg = null;
    }

    public EvApiException(String message, Throwable cause) {
        super(message, cause);
        this.resultCode = null;
        this.resultMsg = null;
    }

    public EvApiException(String resultCode, String resultMsg) {
        super(String.format("공공데이터 EV API 오류 응답 (resultCode=%s, resultMsg=%s)", resultCode, resultMsg));
        this.resultCode = resultCode;
        this.resultMsg = resultMsg;
    }
}
