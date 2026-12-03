package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.PoliticaUpload;
import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.ProcessarVideoPayload;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;
import java.time.Clock;
import java.util.UUID;

/**
 * Confere no armazenamento o arquivo enviado, coloca o vídeo em {@code NA_FILA} e publica {@code
 * video.processar}. Repetir a confirmação não publica o comando de novo.
 */
public class ConfirmarUpload {

  private final VideoRepositorio repositorio;
  private final ArmazenamentoVideos armazenamento;
  private final PublicadorMensagens publicador;
  private final CacheVideos cache;
  private final Transacao transacao;
  private final PoliticaUpload politica;
  private final Clock relogio;

  @SuppressWarnings("java:S107")
  public ConfirmarUpload(
      VideoRepositorio repositorio,
      ArmazenamentoVideos armazenamento,
      PublicadorMensagens publicador,
      CacheVideos cache,
      Transacao transacao,
      PoliticaUpload politica,
      Clock relogio) {
    this.repositorio = repositorio;
    this.armazenamento = armazenamento;
    this.publicador = publicador;
    this.cache = cache;
    this.transacao = transacao;
    this.politica = politica;
    this.relogio = relogio;
  }

  public Video executar(UUID videoId, String usuarioId) {
    Video video = BuscaVideos.doUsuario(repositorio, videoId, usuarioId);
    if (video.status() != StatusVideo.AGUARDANDO_UPLOAD) {
      return video;
    }
    long recebido =
        armazenamento
            .tamanhoDoVideo(video.objetoVideo())
            .orElseThrow(
                () -> new UploadInvalidoException("o arquivo ainda não chegou ao armazenamento"));
    if (recebido <= 0) {
      throw new UploadInvalidoException("o arquivo enviado está vazio");
    }
    if (!politica.cabe(recebido)) {
      armazenamento.removerVideo(video.objetoVideo());
      throw new UploadInvalidoException(politica.acimaDoLimite());
    }
    video.colocarNaFila(recebido, relogio.instant());
    // O comando sai dentro da transação: se a publicação falhar, o status volta e o cliente pode
    // confirmar de novo. Só quem muda o status no banco publica, então não há comando duplicado.
    boolean confirmado =
        transacao.executar(
            () -> {
              if (!repositorio.atualizar(video, StatusVideo.AGUARDANDO_UPLOAD)) {
                return false;
              }
              publicador.enviarComando(
                  Mensagem.nova(
                      ProcessarVideoPayload.TIPO,
                      video.id().toString(),
                      new ProcessarVideoPayload(
                          video.id().toString(), usuarioId, video.objetoVideo())));
              return true;
            });
    if (!confirmado) {
      return BuscaVideos.doUsuario(repositorio, videoId, usuarioId);
    }
    cache.invalidar(usuarioId);
    return video;
  }
}
