package br.com.videonet.video.usecase.video;

/** O armazenamento de objetos não respondeu como esperado. */
public class FalhaArmazenamentoException extends RuntimeException {

  public FalhaArmazenamentoException(String mensagem, Throwable causa) {
    super(mensagem, causa);
  }
}
