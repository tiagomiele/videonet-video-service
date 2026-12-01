package br.com.videonet.video.usecase.mensageria;

/**
 * Payload dos eventos de {@code video.eventos}. Cada tipo usa só parte dos campos: {@code iniciado}
 * tem {@code videoId}; {@code concluido} acrescenta {@code objetoZip} e {@code quantidadeFrames};
 * {@code falhou} acrescenta {@code motivo}.
 */
public record EventoProcessamentoPayload(
    String videoId, String objetoZip, Integer quantidadeFrames, String motivo) {

  public static final String INICIADO = "video.processamento.iniciado";
  public static final String CONCLUIDO = "video.processamento.concluido";
  public static final String FALHOU = "video.processamento.falhou";
}
