package com.pharmastock.config;

import com.pharmastock.security.AuthFailureHandler;
import com.pharmastock.security.AuthSuccessHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.session.HttpSessionEventPublisher;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, AuthSuccessHandler successHandler,
                                                   AuthFailureHandler failureHandler,
                                                   SessionRegistry sessionRegistry) throws Exception {
        http
            .authorizeHttpRequests(auth -> auth
                .requestMatchers("/css/**", "/js/**", "/vendor/**", "/img/**", "/favicon.ico", "/login", "/error", "/error/**").permitAll()
                // Administrator only
                .requestMatchers("/users/**", "/settings/**", "/logs/**",
                        "/swagger-ui/**", "/swagger-ui.html", "/v3/api-docs/**").hasRole("ADMIN")
                // Administrator and Pharmacy Manager
                .requestMatchers("/medicines/manage/**", "/categories/**", "/suppliers/**", "/purchases/**",
                        "/inventory/**", "/reports/**", "/returns/manage/**", "/returns/supplier/**",
                        "/sales/manage/**").hasAnyRole("ADMIN", "MANAGER")
                // Everything else (dashboard, medicine search, customers, sales, customer returns, alerts,
                // notifications, account, API) requires a logged-in user
                .anyRequest().authenticated())
            .formLogin(form -> form
                .loginPage("/login")
                .successHandler(successHandler)
                .failureHandler(failureHandler)
                .permitAll())
            .logout(logout -> logout
                .logoutUrl("/logout")
                .logoutSuccessUrl("/login?logout")
                .invalidateHttpSession(true)
                .deleteCookies("JSESSIONID")
                .permitAll())
            .sessionManagement(sm -> sm
                .maximumSessions(10)
                .sessionRegistry(sessionRegistry))
            .exceptionHandling(ex -> ex.accessDeniedPage("/access-denied"));
        return http.build();
    }
}
