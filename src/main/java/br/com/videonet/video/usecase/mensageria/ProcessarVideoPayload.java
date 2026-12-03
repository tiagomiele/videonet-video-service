package br.com.videonet.video.usecase.mensageria;

/** Payload de {@code video.processar}, conforme o contrato de mensagens. */
public record ProcessarVideoPayload(String videoId, String usuarioId, String objetoVideo) {

  public static final String TIPO = "video.processar";
}
