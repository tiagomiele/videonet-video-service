package br.com.videonet.video.adapter.web;

import br.com.videonet.video.adapter.web.dto.LinkDownloadResponse;
import br.com.videonet.video.adapter.web.dto.SolicitarUploadRequest;
import br.com.videonet.video.adapter.web.dto.UploadResponse;
import br.com.videonet.video.adapter.web.dto.VideoResponse;
import br.com.videonet.video.domain.video.Dono;
import br.com.videonet.video.usecase.video.ConfirmarUpload;
import br.com.videonet.video.usecase.video.GerarLinkDownload;
import br.com.videonet.video.usecase.video.ListarVideos;
import br.com.videonet.video.usecase.video.SolicitarUpload;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/videos")
@Tag(name = "Vídeos", description = "Upload, status e download dos vídeos do usuário do token")
@SecurityRequirement(name = "bearer")
@ApiResponse(responseCode = "401", description = "Token ausente, inválido ou expirado")
public class VideoController {

  private final SolicitarUpload solicitarUpload;
  private final ConfirmarUpload confirmarUpload;
  private final ListarVideos listarVideos;
  private final GerarLinkDownload gerarLinkDownload;

  public VideoController(
      SolicitarUpload solicitarUpload,
      ConfirmarUpload confirmarUpload,
      ListarVideos listarVideos,
      GerarLinkDownload gerarLinkDownload) {
    this.solicitarUpload = solicitarUpload;
    this.confirmarUpload = confirmarUpload;
    this.listarVideos = listarVideos;
    this.gerarLinkDownload = gerarLinkDownload;
  }

  @PostMapping
  @Operation(
      summary = "Registra um vídeo e devolve a URL para enviar o arquivo",
      description =
          "Envie o arquivo com HTTP PUT na uploadUrl e depois chame POST"
              + " /videos/{id}/upload-concluido.")
  @ApiResponse(responseCode = "201", description = "Vídeo criado em AGUARDANDO_UPLOAD")
  @ApiResponse(responseCode = "400", description = "Formato não suportado ou acima do limite")
  public ResponseEntity<UploadResponse> solicitar(
      @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SolicitarUploadRequest pedido) {
    SolicitarUpload.UploadAutorizado autorizado =
        solicitarUpload.executar(dono(jwt), pedido.nomeArquivo(), pedido.tamanhoBytes());
    return ResponseEntity.created(URI.create("/videos/" + autorizado.video().id()))
        .body(UploadResponse.de(autorizado));
  }

  @PostMapping("/{id}/upload-concluido")
  @Operation(summary = "Confirma o upload e coloca o vídeo na fila de processamento")
  @ApiResponse(responseCode = "202", description = "Vídeo em NA_FILA (ou já adiante)")
  @ApiResponse(responseCode = "404", description = "Vídeo não encontrado")
  @ApiResponse(
      responseCode = "422",
      description = "O arquivo não chegou ao armazenamento ou passou do limite")
  public ResponseEntity<VideoResponse> confirmar(
      @AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    return ResponseEntity.status(HttpStatus.ACCEPTED)
        .body(VideoResponse.de(confirmarUpload.executar(id, jwt.getSubject())));
  }

  @GetMapping
  @Operation(summary = "Lista os vídeos do usuário, do mais recente para o mais antigo")
  public List<VideoResponse> listar(@AuthenticationPrincipal Jwt jwt) {
    return listarVideos.doUsuario(jwt.getSubject()).stream().map(VideoResponse::de).toList();
  }

  @GetMapping("/{id}")
  @Operation(summary = "Detalha um vídeo do usuário")
  @ApiResponse(responseCode = "404", description = "Vídeo não encontrado")
  public VideoResponse detalhar(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    return VideoResponse.de(listarVideos.detalhar(id, jwt.getSubject()));
  }

  @GetMapping("/{id}/download")
  @Operation(summary = "Gera o link temporário de download do ZIP de frames")
  @ApiResponse(responseCode = "404", description = "Vídeo não encontrado")
  @ApiResponse(responseCode = "409", description = "O vídeo ainda não está CONCLUIDO")
  public LinkDownloadResponse download(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID id) {
    return LinkDownloadResponse.de(gerarLinkDownload.executar(id, jwt.getSubject()));
  }

  private static Dono dono(Jwt jwt) {
    return new Dono(jwt.getSubject(), jwt.getClaimAsString("email"), jwt.getClaimAsString("nome"));
  }
}
