package br.com.videonet.video.usecase.video;

/** O vídeo não existe ou é de outro usuário (as duas situações dão a mesma resposta). */
public class VideoNaoEncontradoException extends RuntimeException {

  public VideoNaoEncontradoException() {
    super("vídeo não encontrado");
  }
}
