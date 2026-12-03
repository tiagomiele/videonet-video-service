package br.com.videonet.video.usecase.saga;

/** Outro evento mudou o status do vídeo ao mesmo tempo; a mensagem deve ser tentada de novo. */
public class AlteracaoConcorrenteException extends RuntimeException {

  public AlteracaoConcorrenteException(String videoId) {
    super("o status do vídeo " + videoId + " mudou durante o tratamento do evento");
  }
}
