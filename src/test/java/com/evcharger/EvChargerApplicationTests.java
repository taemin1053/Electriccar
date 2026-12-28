package com.evcharger;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = "ev.api.scheduler.enabled=false")
class EvChargerApplicationTests {

    @Test
    @DisplayName("스케줄러를 비활성화한 상태에서 스프링 컨텍스트가 정상적으로 기동된다")
    void contextLoads() {
    }
}
