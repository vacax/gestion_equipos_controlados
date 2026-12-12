package edu.pucmm.eict.gec.security;

import java.util.Optional;

import org.springframework.data.domain.AuditorAware;
import org.springframework.stereotype.Component;

/** Auditor = username autenticado, o {@code "sistema"} si no hay sesión (arranque, tareas internas). */
@Component("auditorAware")
public class AuditorAwareImpl implements AuditorAware<String> {

    public static final String SISTEMA = "sistema";

    @Override
    public Optional<String> getCurrentAuditor() {
        return Optional.of(SecurityUtils.usernameActual().orElse(SISTEMA));
    }
}
