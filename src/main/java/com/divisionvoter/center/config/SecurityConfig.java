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
  SecurityFilterChain filterChain(HttpSecurity http, TokenAuthFilter tokenAuthFilter,
                                  @Value("${dvm.app:all}") String app) throws Exception {
    String role = app == null ? "all" : app.trim().toLowerCase();
    http.csrf(csrf -> csrf.disable())
        .cors(Customizer.withDefaults())
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(auth -> {
          auth.requestMatchers(HttpMethod.OPTIONS, "/**").permitAll();
          auth.requestMatchers("/health").permitAll();
          if ("middleware".equals(role)) {
            auth.requestMatchers("/", "/sync/**", "/api/mobile/**").permitAll();
            auth.anyRequest().denyAll();
          } else if ("center".equals(role)) {
            auth.requestMatchers("/", "/index.html", "/assets/**", "/prajaasetu-logo.png",
                "/login", "/geography", "/parties", "/clients", "/clients/**",
                "/licenses", "/reports").permitAll();
            auth.requestMatchers("/api/auth/login").permitAll();
            auth.requestMatchers("/sync/**", "/api/mobile/**").denyAll();
            auth.anyRequest().authenticated();
          } else {
            auth.requestMatchers("/sync/**", "/api/auth/login", "/api/mobile/**").permitAll();
            auth.anyRequest().authenticated();
          }
        })
        .exceptionHandling(ex -> ex.authenticationEntryPoint((request, response, error) -> {
          response.setStatus(401);
          response.setContentType("application/json");
          response.getWriter().write("{\"error\":\"unauthorized\"}");
        }))
        .addFilterBefore(tokenAuthFilter, UsernamePasswordAuthenticationFilter.class);
    return http.build();
  }
  @Bean
public SecurityFilterChain securityFilterChain(
        HttpSecurity http) throws Exception {

    http
        .csrf(csrf -> csrf.disable())

        .authorizeHttpRequests(auth -> auth

            // Public frontend resources
            .requestMatchers(
                "/",
                "/index.html",
                "/assets/**",
                "/favicon.ico",
                "/login",
                "/login/**"
            ).permitAll()

            // Public authentication APIs
            .requestMatchers(
                "/api/auth/**"
            ).permitAll()

            // All remaining requests require authentication
            .anyRequest().authenticated()
        );

    return http.build();
}
  .authorizeHttpRequests(auth -> auth

    .requestMatchers(
        "/",
        "/index.html",
        "/assets/**",
        "/favicon.ico",
        "/login",
        "/login/**"
    ).permitAll()

    .requestMatchers(
        "/api/auth/**"
    ).permitAll()

    .anyRequest().authenticated()
)
}
