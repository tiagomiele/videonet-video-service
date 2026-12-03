package br.com.videonet.video.domain.video;

/**
 * Ciclo de vida do vídeo: {@code AGUARDANDO_UPLOAD → NA_FILA → PROCESSANDO → CONCLUIDO | ERRO}.
 *
 * <p>De {@code NA_FILA} o vídeo também pode ir direto para {@code CONCLUIDO} ou {@code ERRO}: o
 * evento de início pode chegar depois do resultado (ou se perder), e o resultado não pode ser
 * descartado. Nenhuma transição volta para trás, então um evento atrasado é ignorado.
 */
public enum StatusVideo {
  AGUARDANDO_UPLOAD,
  NA_FILA,
  PROCESSANDO,
  CONCLUIDO,
  ERRO;

  public boolean podeIrPara(StatusVideo destino) {
    return switch (this) {
      case AGUARDANDO_UPLOAD -> destino == NA_FILA;
      case NA_FILA -> destino == PROCESSANDO || destino == CONCLUIDO || destino == ERRO;
      case PROCESSANDO -> destino == CONCLUIDO || destino == ERRO;
      case CONCLUIDO, ERRO -> false;
    };
  }
}
