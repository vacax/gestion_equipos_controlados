package edu.pucmm.eict.gec.support;

import java.time.LocalDateTime;

import edu.pucmm.eict.gec.config.ClockConfig;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;

@TestConfiguration(proxyBeanMethods = false)
public class TestClockConfig {

    public static final LocalDateTime INICIO = LocalDateTime.of(2026, 3, 10, 9, 30);

    @Bean
    @Primary
    public MutableClock relojDePrueba() {
        return new MutableClock(INICIO, ClockConfig.ZONA);
    }
}
