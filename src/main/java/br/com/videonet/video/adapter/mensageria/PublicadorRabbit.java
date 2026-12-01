package br.com.videonet.video.adapter.mensageria;

import br.com.videonet.video.usecase.mensageria.FalhaPublicacaoException;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.NotificacaoErroPayload;
import br.com.videonet.video.usecase.mensageria.ProcessarVideoPayload;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;
import java.time.Duration;
import org.springframework.amqp.AmqpException;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

/** Publica mensagens persistentes e espera o publisher confirm do RabbitMQ. */
public class PublicadorRabbit implements PublicadorMensagens {

  public record Destinos(
      String exchangeComandos,
      String filaProcessar,
      String exchangeNotificacoes,
      String filaNotificacao) {}

  private final RabbitTemplate rabbit;
  private final Destinos destinos;
  private final Duration esperaConfirmacao;

  public PublicadorRabbit(RabbitTemplate rabbit, Destinos destinos, Duration esperaConfirmacao) {
    this.rabbit = rabbit;
    this.destinos = destinos;
    this.esperaConfirmacao = esperaConfirmacao;
  }

  @Override
  public void enviarComando(Mensagem<ProcessarVideoPayload> comando) {
    publicar(destinos.exchangeComandos(), destinos.filaProcessar(), comando);
  }

  @Override
  public void enviarNotificacao(Mensagem<NotificacaoErroPayload> notificacao) {
    publicar(destinos.exchangeNotificacoes(), destinos.filaNotificacao(), notificacao);
  }

  private void publicar(String exchange, String routingKey, Mensagem<?> mensagem) {
    try {
      rabbit.invoke(
          operacoes -> {
            operacoes.convertAndSend(
                exchange,
                routingKey,
                mensagem,
                amqp -> {
                  amqp.getMessageProperties().setMessageId(mensagem.messageId());
                  amqp.getMessageProperties().setCorrelationId(mensagem.correlationId());
                  amqp.getMessageProperties().setType(mensagem.tipo());
                  return amqp;
                });
            operacoes.waitForConfirmsOrDie(esperaConfirmacao.toMillis());
            return null;
          });
    } catch (AmqpException e) {
      throw new FalhaPublicacaoException("o RabbitMQ não confirmou " + mensagem.tipo(), e);
    }
  }
}
