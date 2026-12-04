
package com.divisionvoter.center.config;

import com.divisionvoter.center.staff.TokenAuthFilter;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain filterChain(
            HttpSecurity http,
            TokenAuthFilter tokenAuthFilter,
            @Value("${dvm.app:all}") String app) throws Exception {

        String role = app == null ? "all" : app.trim().toLowerCase();

        http
            .csrf(csrf -> csrf.disable())

            .cors(Customizer.withDefaults())

            .sessionManagement(session ->
                session.sessionCreationPolicy(
                    SessionCreationPolicy.STATELESS
                )
            )

            .authorizeHttpRequests(auth -> {

                auth.requestMatchers(
                    HttpMethod.OPTIONS, "/**"
                ).permitAll();

                auth.requestMatchers("/health").permitAll();

                // CENTER APPLICATION
                if ("center".equals(role)) {

                    auth.requestMatchers(
                        "/",
                        "/index.html",
                        "/assets/**",
                        "/favicon.ico",
                        "/prajaasetu-logo.png",
                        "/login",
                        "/login/**"
                    ).permitAll();

                    auth.requestMatchers(
                        "/api/auth/login"
                    ).permitAll();

                    auth.requestMatchers(
                        "/sync/**",
                        "/api/mobile/**"
                    ).denyAll();

                    auth.anyRequest().authenticated();

                }

                // MIDDLEWARE APPLICATION
                else if ("middleware".equals(role)) {

                    auth.requestMatchers(
                        "/",
                        "/sync/**",
                        "/api/mobile/**"
                    ).permitAll();

                    auth.anyRequest().denyAll();

                }

                // DEFAULT / ALL APPLICATION
                else {

                    auth.requestMatchers(
                        "/",
                        "/index.html",
                        "/assets/**",
                        "/favicon.ico",
                        "/prajaasetu-logo.png",
                        "/login",
                        "/login/**",
                        "/api/auth/login",
                        "/sync/**",
                        "/api/mobile/**"
                    ).permitAll();

                    auth.anyRequest().authenticated();
                }
            })

            .exceptionHandling(ex ->
                ex.authenticationEntryPoint(
                    (request, response, error) -> {
                        response.setStatus(401);
                        response.setContentType("application/json");
                        response.getWriter().write(
                            "{\"error\":\"unauthorized\"}"
                        );
                    }
                )
            )

            .addFilterBefore(
                tokenAuthFilter,
                UsernamePasswordAuthenticationFilter.class
            );

        return http.build();
    }
}
