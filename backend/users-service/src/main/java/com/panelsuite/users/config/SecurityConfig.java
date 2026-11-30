
package com.panelsuite.users.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;

import com.panelsuite.users.entity.User;
import com.panelsuite.users.service.UserService;

import jakarta.servlet.DispatcherType;

@Configuration
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http) throws Exception {

        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(session -> session
                        .sessionCreationPolicy(
                                SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .dispatcherTypeMatchers(
                                DispatcherType.ERROR).permitAll()
                        .requestMatchers("/api/users/me").authenticated()
                        .requestMatchers("/api/users",
                                "/api/users/**").hasRole("ADMINISTRADOR")
                        .anyRequest().denyAll())
                .httpBasic(Customizer.withDefaults());

        return http.build();
    }

    @Bean
    public ApplicationRunner initializeUsers(
            UserService service,
            @Value("${PANAL_DEMO_PASSWORD:}") String password) {

        return args -> {
            if (password.isBlank()) {
                return;
            }

            service.seedUser("U-01", "solicitante",
                    "Usuario 01", password, User.Role.SOLICITANTE);

            service.seedUser("U-02", "resolutor",
                    "Usuario 02", password, User.Role.RESOLUTOR);

            service.seedUser("U-03", "supervisor",
                    "Usuario 03", password, User.Role.SUPERVISOR);

            service.seedUser("U-04", "gerencia",
                    "Usuario 04", password, User.Role.GERENCIA);

            service.seedUser("U-05", "administrador",
                    "Usuario 05", password, User.Role.ADMINISTRADOR);

            service.seedUser("U-06", "solicitante2",
                    "Usuario 06", password, User.Role.SOLICITANTE);

            service.seedUser("U-07", "resolutor2",
                    "Usuario 07", password, User.Role.RESOLUTOR);
        };
    }
}
