package edu.pucmm.eict.gec.security;

import com.vaadin.flow.spring.security.VaadinSecurityConfigurer;

import edu.pucmm.eict.gec.ui.LoginView;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Seguridad (R-56/R-57). Solo son públicos el login, los recursos estáticos de Vaadin y
 * {@code /actuator/health}. CSRF lo gestiona Vaadin. Sin consola de BD.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity(jsr250Enabled = true)
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http.authorizeHttpRequests(auth -> auth
                .requestMatchers("/actuator/health", "/actuator/health/**").permitAll());
        // Las rutas desconocidas las rechaza el router de Vaadin (página 404 amigable), no Spring con un 403 vacío.
        // Siguen exigiendo sesión (anónimo -> login) y cada vista conserva su control de acceso por rol.
        http.with(VaadinSecurityConfigurer.vaadin(), configurer -> configurer
                .loginView(LoginView.class)
                .anyRequest(auth -> auth.authenticated()));
        return http.build();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}
