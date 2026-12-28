package com.evcharger.global.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.time.Duration;

@Configuration
public class RestClientConfig {

    @Bean
    public RestClient evApiRestClient(RestClient.Builder builder, EvApiProperties evApiProperties) {

        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();
        requestFactory.setConnectTimeout(Duration.ofMillis(evApiProperties.getConnectTimeoutMs()));
        requestFactory.setReadTimeout(Duration.ofMillis(evApiProperties.getReadTimeoutMs()));

        return builder
                .requestFactory(requestFactory)
                .messageConverters(converters -> {

                    converters.removeIf(converter -> converter instanceof StringHttpMessageConverter);
                    converters.add(0, new StringHttpMessageConverter(StandardCharsets.UTF_8));
                })
                .build();
    }
}
