package br.com.videonet.video.usecase.mensageria;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Envelope comum a todos os comandos e eventos trocados pelos serviços VideoNet.
 *
 * <p>{@code messageId} identifica a mensagem (idempotência no consumidor) e {@code correlationId}
 * liga todas as mensagens da mesma Saga (rastreio nos logs).
 */
public record Mensagem<T>(
    String messageId, String correlationId, String tipo, Instant ocorridoEm, T payload) {

  public Mensagem {
    exigirTexto(messageId, "messageId");
    exigirTexto(correlationId, "correlationId");
    exigirTexto(tipo, "tipo");
    Objects.requireNonNull(ocorridoEm, "ocorridoEm é obrigatório");
    Objects.requireNonNull(payload, "payload é obrigatório");
  }

  public static <T> Mensagem<T> nova(String tipo, String correlationId, T payload) {
    return new Mensagem<>(
        UUID.randomUUID().toString(), correlationId, tipo, Instant.now(), payload);
  }

  private static void exigirTexto(String valor, String campo) {
    if (valor == null || valor.isBlank()) {
      throw new IllegalArgumentException(campo + " é obrigatório");
    }
  }
}
