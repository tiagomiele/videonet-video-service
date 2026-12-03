package br.com.videonet.video.usecase.video;

/** A confirmação do upload não bate com o que está no armazenamento. */
public class UploadInvalidoException extends RuntimeException {

  public UploadInvalidoException(String mensagem) {
    super(mensagem);
  }
}
