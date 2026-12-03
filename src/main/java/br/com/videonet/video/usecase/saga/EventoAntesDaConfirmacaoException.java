package br.com.videonet.video.usecase.saga;

/**
 * O evento chegou antes do commit da confirmação do upload (o comando é publicado dentro da
 * transação). A mensagem deve ser tentada de novo, quando o vídeo já estiver em {@code NA_FILA}.
 */
public class EventoAntesDaConfirmacaoException extends RuntimeException {

  public EventoAntesDaConfirmacaoException(String videoId) {
    super("o vídeo " + videoId + " ainda não teve o upload confirmado");
  }
}
