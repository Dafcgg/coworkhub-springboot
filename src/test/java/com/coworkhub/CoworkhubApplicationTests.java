package com.coworkhub;

import static org.assertj.core.api.Assertions.assertThat;

import com.coworkhub.business.service.SystemInfoService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class CoworkhubApplicationTests {

    @Autowired
    private SystemInfoService systemInfoService;

    @Test
    void contextLoadsAndUsesConfiguredTimezone() {
        assertThat(systemInfoService.activeTimezone()).isEqualTo("America/Bogota");
        assertThat(systemInfoService.currentUtcInstant()).isNotNull();
    }
}
