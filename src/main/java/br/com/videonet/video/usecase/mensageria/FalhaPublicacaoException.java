package br.com.videonet.video.usecase.mensageria;

/** O broker não confirmou a mensagem. */
public class FalhaPublicacaoException extends RuntimeException {

  public FalhaPublicacaoException(String mensagem, Throwable causa) {
    super(mensagem, causa);
  }
}
