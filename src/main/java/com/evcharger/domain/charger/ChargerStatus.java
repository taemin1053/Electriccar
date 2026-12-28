package com.evcharger.domain.charger;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ChargerStatus {

    UNKNOWN(0, "알수없음"),

    COMM_ERROR(1, "통신이상"),

    AVAILABLE(2, "충전대기"),

    CHARGING(3, "충전중"),

    STOPPED(4, "운영중지"),

    MAINTENANCE(5, "점검중"),

    RESERVED(6, "예약중"),

    UNCONFIRMED(9, "상태미확인");

    private final int code;

    private final String description;

    public static ChargerStatus fromCode(int code) {
        for (ChargerStatus status : values()) {
            if (status.code == code) {
                return status;
            }
        }
        return UNKNOWN;
    }

    public boolean isImmediateFault() {
        return this == STOPPED || this == MAINTENANCE;
    }

    public boolean isCommError() {
        return this == COMM_ERROR;
    }

    public boolean isAvailable() {
        return this == AVAILABLE;
    }
}
