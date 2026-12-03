package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import java.time.Instant;
import java.util.UUID;

/** O que o usuário vê de um vídeo (sem dados internos como a chave dos objetos). */
public record ResumoVideo(
    UUID id,
    String nomeArquivo,
    long tamanhoBytes,
    StatusVideo status,
    Integer quantidadeFrames,
    String motivoErro,
    Instant criadoEm,
    Instant atualizadoEm) {

  public static ResumoVideo de(Video video) {
    return new ResumoVideo(
        video.id(),
        video.arquivo().nome(),
        video.arquivo().tamanhoBytes(),
        video.status(),
        video.processamento().quantidadeFrames(),
        video.processamento().motivoErro(),
        video.criadoEm(),
        video.atualizadoEm());
  }
}
