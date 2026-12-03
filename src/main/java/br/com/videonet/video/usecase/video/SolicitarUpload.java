package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.ArquivoVideo;
import br.com.videonet.video.domain.video.Dono;
import br.com.videonet.video.domain.video.PoliticaUpload;
import br.com.videonet.video.domain.video.Video;
import java.time.Clock;
import java.time.Duration;
import java.util.UUID;

/** Registra o vídeo em {@code AGUARDANDO_UPLOAD} e gera a URL de envio direto ao armazenamento. */
public class SolicitarUpload {

  public record UploadAutorizado(Video video, UrlAssinada url) {}

  private final VideoRepositorio repositorio;
  private final ArmazenamentoVideos armazenamento;
  private final CacheVideos cache;
  private final PoliticaUpload politica;
  private final Duration validadeUrl;
  private final Clock relogio;

  public SolicitarUpload(
      VideoRepositorio repositorio,
      ArmazenamentoVideos armazenamento,
      CacheVideos cache,
      PoliticaUpload politica,
      Duration validadeUrl,
      Clock relogio) {
    this.repositorio = repositorio;
    this.armazenamento = armazenamento;
    this.cache = cache;
    this.politica = politica;
    this.validadeUrl = validadeUrl;
    this.relogio = relogio;
  }

  public UploadAutorizado executar(Dono dono, String nomeArquivo, long tamanhoBytes) {
    ArquivoVideo arquivo = politica.validar(nomeArquivo, tamanhoBytes);
    Video video = Video.novo(UUID.randomUUID(), dono, arquivo, relogio.instant());
    UrlAssinada url =
        armazenamento.urlParaEnvio(
            video.objetoVideo(), video.arquivo().tamanhoBytes(), validadeUrl);
    repositorio.salvarNovo(video);
    cache.invalidar(dono.usuarioId());
    return new UploadAutorizado(video, url);
  }
}
