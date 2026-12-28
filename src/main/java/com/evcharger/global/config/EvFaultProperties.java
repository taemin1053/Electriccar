package com.evcharger.global.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

@Getter
@Setter
@ConfigurationProperties(prefix = "ev.fault")
public class EvFaultProperties {

    private long commErrorThresholdHours = 48L;
}
