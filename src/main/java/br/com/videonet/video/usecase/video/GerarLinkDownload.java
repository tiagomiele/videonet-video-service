package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import java.time.Duration;
import java.util.UUID;

/** Gera o link temporário de download do ZIP de frames. */
public class GerarLinkDownload {

  private final VideoRepositorio repositorio;
  private final ArmazenamentoVideos armazenamento;
  private final Duration validadeUrl;

  public GerarLinkDownload(
      VideoRepositorio repositorio, ArmazenamentoVideos armazenamento, Duration validadeUrl) {
    this.repositorio = repositorio;
    this.armazenamento = armazenamento;
    this.validadeUrl = validadeUrl;
  }

  public UrlAssinada executar(UUID videoId, String usuarioId) {
    Video video = BuscaVideos.doUsuario(repositorio, videoId, usuarioId);
    if (video.status() != StatusVideo.CONCLUIDO) {
      throw new VideoNaoConcluidoException(video.status());
    }
    return armazenamento.urlParaDownload(
        video.processamento().objetoZip(),
        video.arquivo().nomeSemExtensao() + "-frames.zip",
        validadeUrl);
  }
}
