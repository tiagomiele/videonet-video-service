package br.com.videonet.video.adapter.web.dto;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.usecase.video.SolicitarUpload.UploadAutorizado;
import io.swagger.v3.oas.annotations.media.Schema;
import java.time.Instant;
import java.util.UUID;

public record UploadResponse(
    UUID id,
    StatusVideo status,
    String nomeArquivo,
    @Schema(description = "Envie o arquivo com HTTP PUT nesta URL antes de confirmar o upload")
        String uploadUrl,
    String metodoUpload,
    Instant expiraEm) {

  public static UploadResponse de(UploadAutorizado autorizado) {
    return new UploadResponse(
        autorizado.video().id(),
        autorizado.video().status(),
        autorizado.video().arquivo().nome(),
        autorizado.url().url(),
        "PUT",
        autorizado.url().expiraEm());
  }
}
