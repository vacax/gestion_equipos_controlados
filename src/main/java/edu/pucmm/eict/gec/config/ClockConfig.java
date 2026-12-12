package edu.pucmm.eict.gec.config;

import java.time.Clock;
import java.time.ZoneId;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** Reloj único de la aplicación: toda "fecha de hoy" sale de este bean. */
@Configuration(proxyBeanMethods = false)
public class ClockConfig {

    public static final ZoneId ZONA = ZoneId.of("America/Santo_Domingo");

    @Bean
    public Clock clock() {
        return Clock.system(ZONA);
    }
}
