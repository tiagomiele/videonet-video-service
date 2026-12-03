package br.com.videonet.video.adapter.web.dto;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.video.ResumoVideo;
import java.time.Instant;
import java.util.UUID;

public record VideoResponse(
    UUID id,
    String nomeArquivo,
    long tamanhoBytes,
    StatusVideo status,
    Integer quantidadeFrames,
    String motivoErro,
    Instant criadoEm,
    Instant atualizadoEm) {

  public static VideoResponse de(ResumoVideo v) {
    return new VideoResponse(
        v.id(),
        v.nomeArquivo(),
        v.tamanhoBytes(),
        v.status(),
        v.quantidadeFrames(),
        v.motivoErro(),
        v.criadoEm(),
        v.atualizadoEm());
  }

  public static VideoResponse de(Video video) {
    return de(ResumoVideo.de(video));
  }
}
