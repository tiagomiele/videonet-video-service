package br.com.videonet.video.adapter.cache;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.usecase.video.ResumoVideo;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

class CacheVideosRedisTest {

  @SuppressWarnings("unchecked")
  private final ValueOperations<String, String> valores = mock(ValueOperations.class);

  private final StringRedisTemplate redis = mock(StringRedisTemplate.class);
  private final CacheVideosRedis cache =
      new CacheVideosRedis(
          redis, new ObjectMapper().registerModule(new JavaTimeModule()), Duration.ofSeconds(60));

  @Test
  void redisForaDoArNaoDerrubaAConsulta() {
    RedisConnectionFailureException fora = new RedisConnectionFailureException("fora");
    when(redis.opsForValue()).thenThrow(fora);
    when(redis.delete(anyString())).thenThrow(fora);
    ResumoVideo resumo =
        new ResumoVideo(
            UUID.randomUUID(),
            "a.mp4",
            1,
            StatusVideo.NA_FILA,
            null,
            null,
            Instant.EPOCH,
            Instant.EPOCH);

    assertThat(cache.buscar("u")).isEmpty();
    cache.guardar("u", List.of(resumo));
    cache.invalidar("u");
  }

  @Test
  void valorCorrompidoEhTratadoComoAusente() {
    when(redis.opsForValue()).thenReturn(valores);
    when(valores.get(any())).thenReturn("{nao-e-json");
    assertThat(cache.buscar("u")).isEmpty();
  }
}
