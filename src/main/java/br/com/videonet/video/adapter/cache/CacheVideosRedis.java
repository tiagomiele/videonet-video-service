package br.com.videonet.video.adapter.cache;

import br.com.videonet.video.usecase.video.CacheVideos;
import br.com.videonet.video.usecase.video.ResumoVideo;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * Lista de vídeos por usuário no Redis, em JSON. Se o Redis falhar, a consulta segue direto no
 * banco; a validade curta limita o tempo de um valor antigo caso uma invalidação falhe.
 */
public class CacheVideosRedis implements CacheVideos {

  private static final Logger LOG = LoggerFactory.getLogger(CacheVideosRedis.class);
  private static final String PREFIXO = "videonet:videos:usuario:";
  private static final TypeReference<List<ResumoVideo>> TIPO = new TypeReference<>() {};

  private final StringRedisTemplate redis;
  private final ObjectMapper json;
  private final Duration validade;

  public CacheVideosRedis(StringRedisTemplate redis, ObjectMapper json, Duration validade) {
    this.redis = redis;
    this.json = json;
    this.validade = validade;
  }

  @Override
  public Optional<List<ResumoVideo>> buscar(String usuarioId) {
    try {
      String valor = redis.opsForValue().get(PREFIXO + usuarioId);
      return valor == null ? Optional.empty() : Optional.of(json.readValue(valor, TIPO));
    } catch (JsonProcessingException | RuntimeException e) {
      LOG.warn("Cache de vídeos indisponível na leitura: {}", e.getMessage());
      return Optional.empty();
    }
  }

  @Override
  public void guardar(String usuarioId, List<ResumoVideo> videos) {
    try {
      redis.opsForValue().set(PREFIXO + usuarioId, json.writeValueAsString(videos), validade);
    } catch (JsonProcessingException | RuntimeException e) {
      LOG.warn("Cache de vídeos indisponível na gravação: {}", e.getMessage());
    }
  }

  @Override
  public void invalidar(String usuarioId) {
    try {
      redis.delete(PREFIXO + usuarioId);
    } catch (RuntimeException e) {
      LOG.warn("Cache de vídeos indisponível na invalidação: {}", e.getMessage());
    }
  }
}
