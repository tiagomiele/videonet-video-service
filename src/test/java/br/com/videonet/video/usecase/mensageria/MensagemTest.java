package br.com.videonet.video.usecase.mensageria;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import org.junit.jupiter.api.Test;

class MensagemTest {

  @Test
  void novaGeraMessageIdEMantemCorrelationId() {
    Mensagem<String> mensagem = Mensagem.nova("video.processar", "corr-1", "payload");

    assertThat(mensagem.messageId()).hasSize(36);
    assertThat(mensagem.correlationId()).isEqualTo("corr-1");
    assertThat(mensagem.tipo()).isEqualTo("video.processar");
    assertThat(mensagem.ocorridoEm()).isNotNull();
    assertThat(mensagem.payload()).isEqualTo("payload");
  }

  @Test
  void exigeCamposObrigatorios() {
    Instant agora = Instant.now();
    assertThatThrownBy(() -> new Mensagem<>(null, "c", "t", agora, "p"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("messageId");
    assertThatThrownBy(() -> new Mensagem<>("m", " ", "t", agora, "p"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("correlationId");
    assertThatThrownBy(() -> new Mensagem<>("m", "c", "", agora, "p"))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("tipo");
    assertThatThrownBy(() -> new Mensagem<>("m", "c", "t", null, "p"))
        .isInstanceOf(NullPointerException.class);
    assertThatThrownBy(() -> new Mensagem<>("m", "c", "t", agora, null))
        .isInstanceOf(NullPointerException.class);
  }
}
