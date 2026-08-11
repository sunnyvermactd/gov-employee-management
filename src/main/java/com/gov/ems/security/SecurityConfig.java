package com.gov.ems.security;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final UserDetailsServiceImpl userDetailsService;
    private final JwtAuthenticationFilter jwtAuthenticationFilter;

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider authProvider = new DaoAuthenticationProvider();

        authProvider.setUserDetailsService(userDetailsService);
        authProvider.setPasswordEncoder(passwordEncoder());

        return authProvider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authConfig) throws Exception {

        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
            .csrf(AbstractHttpConfigurer::disable)

            .cors(AbstractHttpConfigurer::disable)

            .headers(headers -> headers
                    .frameOptions(
                            HeadersConfigurer.FrameOptionsConfig::sameOrigin
                    )
            )

            .sessionManagement(session -> session
                    .sessionCreationPolicy(SessionCreationPolicy.IF_REQUIRED)
            )

            .authorizeHttpRequests(auth -> auth

                    // ==============================
                    // PUBLIC WEB UI & API
                    // ==============================
                    .requestMatchers(
                            "/",
                            "/signup",
                            "/signin",
                            "/forgot-password",
                            "/logout",
                            "/api/auth/**",
                            "/css/**",
                            "/js/**",
                            "/images/**",
                            "/h2-console/**",
                            "/error"
                    ).permitAll()

                    // ==============================
                    // SUPER ADMIN
                    // ==============================
                    .requestMatchers(
                            "/api/admin/**",
                            "/admin/**"
                    ).hasRole("SUPER_ADMIN")

                    // ==============================
                    // DEPARTMENT ADMIN + SUPER ADMIN
                    // ==============================
                    .requestMatchers(
                            "/api/employees/**",
                            "/employees/**",
                            "/dashboard"
                    ).hasAnyRole(
                            "DEPARTMENT_ADMIN",
                            "SUPER_ADMIN"
                    )

                    // ==============================
                    // EVERYTHING ELSE
                    // ==============================
                    .anyRequest().authenticated()
            )

            .authenticationProvider(authenticationProvider())

            // JWT filter
            .addFilterBefore(
                    jwtAuthenticationFilter,
                    UsernamePasswordAuthenticationFilter.class
            )

            // ==============================
            // LOGOUT
            // ==============================
            .logout(logout -> logout
                    .logoutUrl("/logout")
                    .logoutSuccessUrl("/signin?logout")
                    .invalidateHttpSession(true)
                    .clearAuthentication(true)
                    .deleteCookies("JSESSIONID", "jwt_token")
                    .permitAll()
            );

        return http.build();
    }
}