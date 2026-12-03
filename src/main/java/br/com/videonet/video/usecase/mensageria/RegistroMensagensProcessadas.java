package br.com.videonet.video.usecase.mensageria;

/** Idempotência dos consumidores pelo {@code messageId}. */
public interface RegistroMensagensProcessadas {

  /**
   * Registra a mensagem dentro da transação corrente.
   *
   * @return {@code false} se ela já tinha sido registrada (mensagem repetida)
   */
  boolean registrarSeNova(String messageId);
}
