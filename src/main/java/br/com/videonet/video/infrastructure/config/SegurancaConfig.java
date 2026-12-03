package br.com.videonet.video.infrastructure.config;

import java.time.Duration;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.client.RestTemplateBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.jwt.JwtClaimValidator;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SegurancaConfig {

  @Bean
  SecurityFilterChain segurancaHttp(HttpSecurity http) throws Exception {
    // API stateless sem cookies: o token vai no header Authorization, então não há CSRF a proteger.
    return http.csrf(AbstractHttpConfigurer::disable) // NOSONAR
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .authorizeHttpRequests(
            regras ->
                regras
                    .requestMatchers("/videos", "/videos/**")
                    .authenticated()
                    .requestMatchers(
                        HttpMethod.GET,
                        "/",
                        "/index.html",
                        "/app.js",
                        "/estilo.css",
                        "/favicon.ico",
                        "/demo/config")
                    .permitAll()
                    .requestMatchers(
                        "/error",
                        "/actuator/**",
                        "/v3/api-docs/**",
                        "/swagger-ui/**",
                        "/swagger-ui.html")
                    .permitAll()
                    .anyRequest()
                    .denyAll())
        .oauth2ResourceServer(o -> o.jwt(jwt -> {}))
        .build();
  }

  /**
   * Valida o JWT RS256 do Auth Service pela JWKS (buscada sob demanda e mantida em cache), além de
   * {@code exp}, {@code iss}, {@code aud} e a presença do e-mail usado nas notificações.
   */
  @Bean
  JwtDecoder jwtDecoder(
      RestTemplateBuilder rest,
      @Value("${videonet.jwt.jwks-url}") String jwksUrl,
      @Value("${videonet.jwt.emissor}") String emissor,
      @Value("${videonet.jwt.audiencia}") String audiencia) {
    NimbusJwtDecoder decoder =
        NimbusJwtDecoder.withJwkSetUri(jwksUrl)
            .jwsAlgorithm(SignatureAlgorithm.RS256)
            .restOperations(
                rest.connectTimeout(Duration.ofSeconds(3))
                    .readTimeout(Duration.ofSeconds(3))
                    .build())
            .build();
    decoder.setJwtValidator(
        new DelegatingOAuth2TokenValidator<>(
            JwtValidators.createDefaultWithIssuer(emissor),
            new JwtClaimValidator<List<String>>(
                JwtClaimNames.AUD, aud -> aud != null && aud.contains(audiencia)),
            new JwtClaimValidator<String>(JwtClaimNames.SUB, sub -> sub != null && !sub.isBlank()),
            new JwtClaimValidator<String>("email", email -> email != null && !email.isBlank())));
    return decoder;
  }
}
