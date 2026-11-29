package com.serviceflow.config;

import com.serviceflow.repo.UserRepository;
import com.serviceflow.security.JwtAuthFilter;
import com.serviceflow.security.JwtService;
import com.serviceflow.security.RateLimitFilter;
import com.serviceflow.security.SecurityHeadersFilter;
import com.serviceflow.security.SlidingWindowLimiter;
import com.serviceflow.web.ApiResponses;
import java.util.List;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.channel.ChannelProcessingFilter;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12); // verifies $2a/$2b/$2y hashes, so Python-created accounts keep working
    }

    @Bean
    SlidingWindowLimiter slidingWindowLimiter() {
        return new SlidingWindowLimiter();
    }

    @Bean
    @Primary
    CorsConfigurationSource corsConfigurationSource(AppProperties props) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(props.corsOrigins());
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("X-Total-Count"));
        cors.setAllowCredentials(true);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", cors);
        return source;
    }

    @Bean
    SecurityFilterChain filterChain(HttpSecurity http, JwtService jwt, UserRepository users, SlidingWindowLimiter limiter,
                                    AppProperties props,
                                    @Qualifier("corsConfigurationSource") CorsConfigurationSource corsSource) throws Exception {
        http
                .csrf(AbstractHttpConfigurer::disable) // stateless bearer-token API: no cookies, no CSRF surface
                .cors(c -> c.configurationSource(corsSource))
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(h -> h.frameOptions(f -> f.deny()).httpStrictTransportSecurity(hsts -> hsts.disable())
                        .cacheControl(cache -> cache.disable())) // headers are set by SecurityHeadersFilter / resource handlers
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/auth/register", "/api/auth/login", "/api/health/**", "/api/services/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/technicians/match", "/api/technicians/{id:[0-9]+}").permitAll()
                        .requestMatchers("/api/**").authenticated()
                        .anyRequest().permitAll()) // the React app's static files
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) -> {
                            res.setHeader("WWW-Authenticate", "Bearer");
                            ApiResponses.error(res, 401, "Could not validate credentials");
                        })
                        .accessDeniedHandler((req, res, ex) ->
                                ApiResponses.error(res, 403, "You do not have permission to perform this action")))
                .addFilterBefore(new SecurityHeadersFilter(props), ChannelProcessingFilter.class)
                .addFilterBefore(new RateLimitFilter(limiter, props), UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(new JwtAuthFilter(jwt, users), UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
