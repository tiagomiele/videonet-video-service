package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.StatusVideo;

/** O download só existe para vídeos {@code CONCLUIDO}. */
public class VideoNaoConcluidoException extends RuntimeException {

  public VideoNaoConcluidoException(StatusVideo status) {
    super("o ZIP ainda não está disponível; status atual: " + status);
  }
}
