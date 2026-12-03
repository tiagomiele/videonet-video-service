package br.com.videonet.video.domain.video;

/** Violação de uma regra do domínio (dado inválido). */
public class RegraDeNegocioException extends RuntimeException {

  public RegraDeNegocioException(String mensagem) {
    super(mensagem);
  }
}
