package br.com.videonet.video.adapter.web.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public record SolicitarUploadRequest(
    @Schema(example = "aula-01.mp4") @NotBlank String nomeArquivo,
    @Schema(example = "73400320", description = "Tamanho do arquivo em bytes") @NotNull @Positive
        Long tamanhoBytes) {}
