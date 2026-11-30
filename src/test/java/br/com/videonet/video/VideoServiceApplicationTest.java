package br.com.videonet.video;

import static org.assertj.core.api.Assertions.assertThat;

import br.com.videonet.video.adapter.web.CorrelationIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

@AutoConfigureObservability
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class VideoServiceApplicationTest {

  @Autowired private TestRestTemplate rest;

  @Test
  void healthRespondeUp() {
    assertThat(rest.getForObject("/actuator/health", String.class)).contains("UP");
    assertThat(rest.getForObject("/actuator/health/liveness", String.class)).contains("UP");
    assertThat(rest.getForObject("/actuator/health/readiness", String.class)).contains("UP");
  }

  @Test
  void expoeMetricasPrometheus() {
    assertThat(rest.getForObject("/actuator/prometheus", String.class))
        .contains("jvm_memory_used_bytes")
        .contains("application=\"videonet-video-service\"");
  }

  @Test
  void publicaContratoOpenApi() {
    ResponseEntity<String> resposta = rest.getForEntity("/v3/api-docs", String.class);
    assertThat(resposta.getStatusCode()).isEqualTo(HttpStatus.OK);
    assertThat(resposta.getBody()).contains("VideoNet Video Service");
  }

  @Test
  void devolveCorrelationIdRecebido() {
    HttpHeaders headers = new HttpHeaders();
    headers.set(CorrelationIdFilter.HEADER, "teste-123");
    ResponseEntity<String> resposta =
        rest.exchange("/actuator/health", HttpMethod.GET, new HttpEntity<>(headers), String.class);
    assertThat(resposta.getHeaders().getFirst(CorrelationIdFilter.HEADER)).isEqualTo("teste-123");
  }
}
