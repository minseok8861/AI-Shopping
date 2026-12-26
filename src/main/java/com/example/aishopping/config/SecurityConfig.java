package com.example.aishopping.config;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
@EnableWebSecurity
public class SecurityConfig {
  @Bean
  PasswordEncoder passwordEncoder() {
    return new BCryptPasswordEncoder();
  }

  private void respondWithJson(HttpServletResponse res, int statusCode, String text)
      throws IOException {
    res.setStatus(statusCode);
    res.setCharacterEncoding(StandardCharsets.UTF_8.name());
    res.setContentType(MediaType.APPLICATION_JSON_VALUE);
    res.getWriter().write("{\"message\":\"" + text + "\"}");
  }

  @Bean
  SecurityFilterChain appFilterChain(HttpSecurity http) throws Exception {
    return http.csrf(AbstractHttpConfigurer::disable)
        .cors(Customizer.withDefaults())
        .authorizeHttpRequests(rules ->
            rules
                .requestMatchers("/member/me/**", "/cart/**")
                .authenticated()
                .anyRequest()
                .permitAll())
        .exceptionHandling(ex ->
            ex.authenticationEntryPoint((req, res, err) ->
                    respondWithJson(res, HttpServletResponse.SC_UNAUTHORIZED, "로그인이 필요합니다."))
                .accessDeniedHandler((req, res, err) ->
                    respondWithJson(res, HttpServletResponse.SC_FORBIDDEN, "접근 권한이 없습니다.")))
        .formLogin(login ->
            login
                .loginProcessingUrl("/login")
                .usernameParameter("email")
                .passwordParameter("password")
                .successHandler((req, res, auth) ->
                    respondWithJson(res, HttpServletResponse.SC_OK, "로그인되었습니다."))
                .failureHandler((req, res, err) ->
                    respondWithJson(
                        res, HttpServletResponse.SC_UNAUTHORIZED, "이메일 또는 비밀번호가 올바르지 않습니다.")))
        .logout(out ->
            out.logoutUrl("/logout")
                .invalidateHttpSession(true)
                .clearAuthentication(true)
                .deleteCookies("JSESSIONID")
                .logoutSuccessHandler((req, res, auth) ->
                    respondWithJson(res, HttpServletResponse.SC_OK, "로그아웃되었습니다.")))
        .build();
  }

  @Bean
  CorsConfigurationSource corsPolicySource() {
    CorsConfiguration policy = new CorsConfiguration();
    policy.setAllowedOrigins(List.of("http://localhost:3000", "http://localhost:5173"));
    policy.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    policy.setAllowedHeaders(List.of("*"));
    policy.setAllowCredentials(true);

    UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
    source.registerCorsConfiguration("/**", policy);
    return source;
  }

  @Bean
  AuthenticationManager authenticationManager(
      AuthenticationConfiguration authenticationConfiguration) throws Exception {
    return authenticationConfiguration.getAuthenticationManager();
  }
}
