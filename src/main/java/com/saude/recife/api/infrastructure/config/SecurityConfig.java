package com.saude.recife.api.infrastructure.config;

import com.saude.recife.api.infrastructure.config.security.JwtAuthenticationFilter;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final List<String> allowedOrigins;

    public SecurityConfig(JwtAuthenticationFilter jwtAuthenticationFilter,
                          @Value("${app.cors.allowed-origins:http://localhost:5173,http://localhost:3000}") String origins) {
        this.jwtAuthenticationFilter = jwtAuthenticationFilter;
        this.allowedOrigins = Arrays.stream(origins.split(",")).map(String::trim).toList();
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .cors(Customizer.withDefaults())
                .csrf(csrf -> csrf.disable())
                .httpBasic(basic -> basic.disable())
                .formLogin(form -> form.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((request, response, error) -> {
                            response.setHeader("WWW-Authenticate", "Bearer");
                            escreverErro(response, HttpStatus.UNAUTHORIZED, "Autenticação necessária ou token inválido.");
                        })
                        .accessDeniedHandler((request, response, error) ->
                                escreverErro(response, HttpStatus.FORBIDDEN, "Acesso não permitido para este perfil.")))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**").permitAll()
                        .requestMatchers("/v3/api-docs", "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/error").permitAll()
                        .requestMatchers(HttpMethod.GET, "/especialidades", "/especialidades/**").permitAll()
                        .requestMatchers("/profissionais/me/**").hasRole("PROFISSIONAL")
                        .requestMatchers("/agendamentos/profissional/**").hasRole("PROFISSIONAL")
                        .requestMatchers("/agendamentos/admin/**").hasRole("ADMIN")
                        .requestMatchers("/disponibilidades/profissional/**").hasRole("PROFISSIONAL")
                        .requestMatchers("/pacientes/me", "/pacientes/me/**").hasRole("PACIENTE")
                        .requestMatchers("/pacientes", "/pacientes/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/pre-triagens", "/pre-triagens/**")
                        .hasRole("PACIENTE")

                        .requestMatchers(HttpMethod.POST, "/agendamentos", "/agendamentos-exame").hasRole("PACIENTE")
                        .requestMatchers(HttpMethod.GET, "/agendamentos/me").hasRole("PACIENTE")
                        .requestMatchers(HttpMethod.PATCH, "/agendamentos/*/cancelar").hasRole("PACIENTE")

                        // Escrita em cadastros: somente ADMIN
                        .requestMatchers(HttpMethod.POST, "/clinicas/**", "/profissionais/**", "/especialidades/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PUT, "/clinicas/**", "/profissionais/**", "/especialidades/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/clinicas/**", "/profissionais/**", "/especialidades/**").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.DELETE, "/clinicas/**", "/profissionais/**", "/especialidades/**").hasRole("ADMIN")

                        .requestMatchers("/usuarios/**").hasRole("ADMIN")
                        .anyRequest().authenticated()
                )
                .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private static void escreverErro(HttpServletResponse response, HttpStatus status,
                                     String mensagem) throws IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType("application/json");
        // Apenas mensagens constantes definidas acima; nunca dados da requisição.
        response.getWriter().write("{\"erro\":\"" + mensagem + "\"}");
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}