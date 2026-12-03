package br.com.videonet.video.usecase.mensageria;

/** Payload de {@code video.notificar.erro}, conforme o contrato de mensagens. */
public record NotificacaoErroPayload(
    String videoId, String usuarioId, String email, String nomeArquivo, String motivo) {

  public static final String TIPO = "video.notificar.erro";
}
