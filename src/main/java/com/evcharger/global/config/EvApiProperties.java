package com.evcharger.global.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "ev.api")
public class EvApiProperties {

    private String baseUrl = "https://apis.data.go.kr/B552584/EvCharger";

    private String serviceKey = "";

    private String zcode = "11";

    private List<String> targetZscodes = new ArrayList<>();

    private int periodMinutes = 5;

    private int numOfRows = 9999;

    private String dataType = "XML";

    private int connectTimeoutMs = 5000;

    private int readTimeoutMs = 15000;

    private Scheduler scheduler = new Scheduler();

    @Getter
    @Setter
    public static class Scheduler {

        private boolean enabled = true;
    }
}
