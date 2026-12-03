package br.com.videonet.video.infrastructure.config;

import br.com.videonet.video.adapter.cache.CacheVideosRedis;
import br.com.videonet.video.domain.video.PoliticaUpload;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;
import br.com.videonet.video.usecase.mensageria.RegistroMensagensProcessadas;
import br.com.videonet.video.usecase.saga.SolicitarNotificacao;
import br.com.videonet.video.usecase.saga.TratarEventoProcessamento;
import br.com.videonet.video.usecase.video.ArmazenamentoVideos;
import br.com.videonet.video.usecase.video.CacheVideos;
import br.com.videonet.video.usecase.video.ConfirmarUpload;
import br.com.videonet.video.usecase.video.GerarLinkDownload;
import br.com.videonet.video.usecase.video.ListarVideos;
import br.com.videonet.video.usecase.video.SolicitarUpload;
import br.com.videonet.video.usecase.video.Transacao;
import br.com.videonet.video.usecase.video.VideoRepositorio;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Duration;
import java.util.Set;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.util.unit.DataSize;

/** Composition root: liga os casos de uso às implementações dos adaptadores. */
@Configuration
public class CasosDeUsoConfig {

  @Bean
  Clock relogio() {
    return Clock.systemUTC();
  }

  @Bean
  PoliticaUpload politicaUpload(
      @Value("${videonet.upload.extensoes}") Set<String> extensoes,
      @Value("${videonet.upload.tamanho-maximo}") DataSize tamanhoMaximo) {
    return new PoliticaUpload(extensoes, tamanhoMaximo.toBytes());
  }

  @Bean
  CacheVideos cacheVideos(
      StringRedisTemplate redis,
      ObjectMapper objectMapper,
      @Value("${videonet.cache.validade}") Duration validade) {
    return new CacheVideosRedis(redis, objectMapper, validade);
  }

  @Bean
  SolicitarUpload solicitarUpload(
      VideoRepositorio repositorio,
      ArmazenamentoVideos armazenamento,
      CacheVideos cache,
      PoliticaUpload politica,
      @Value("${videonet.upload.validade-url}") Duration validadeUrl,
      Clock relogio) {
    return new SolicitarUpload(repositorio, armazenamento, cache, politica, validadeUrl, relogio);
  }

  @Bean
  ConfirmarUpload confirmarUpload(
      VideoRepositorio repositorio,
      ArmazenamentoVideos armazenamento,
      PublicadorMensagens publicador,
      CacheVideos cache,
      Transacao transacao,
      PoliticaUpload politica,
      Clock relogio) {
    return new ConfirmarUpload(
        repositorio, armazenamento, publicador, cache, transacao, politica, relogio);
  }

  @Bean
  ListarVideos listarVideos(VideoRepositorio repositorio, CacheVideos cache) {
    return new ListarVideos(repositorio, cache);
  }

  @Bean
  GerarLinkDownload gerarLinkDownload(
      VideoRepositorio repositorio,
      ArmazenamentoVideos armazenamento,
      @Value("${videonet.download.validade-url}") Duration validadeUrl) {
    return new GerarLinkDownload(repositorio, armazenamento, validadeUrl);
  }

  @Bean
  SolicitarNotificacao solicitarNotificacao(PublicadorMensagens publicador) {
    return new SolicitarNotificacao(publicador);
  }

  @Bean
  TratarEventoProcessamento tratarEventoProcessamento(
      VideoRepositorio repositorio,
      RegistroMensagensProcessadas registro,
      SolicitarNotificacao solicitarNotificacao,
      CacheVideos cache,
      Transacao transacao,
      Clock relogio) {
    return new TratarEventoProcessamento(
        repositorio, registro, solicitarNotificacao, cache, transacao, relogio);
  }
}
