package br.com.videonet.video.infrastructure.config;

import br.com.videonet.video.adapter.mensageria.PublicadorRabbit;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Declarable;
import org.springframework.amqp.core.Declarables;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.amqp.support.converter.Jackson2JsonMessageConverter;
import org.springframework.amqp.support.converter.MessageConverter;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Declara exchanges, filas e DLQs usadas pelo Video Service com os mesmos argumentos do {@code
 * videonet-database-infra} (a declaração é idempotente), para o serviço subir mesmo sem a
 * inicialização da infra.
 */
@Configuration
public class RabbitConfig {

  @Bean
  MessageConverter conversorJson(ObjectMapper objectMapper) {
    Jackson2JsonMessageConverter conversor = new Jackson2JsonMessageConverter(objectMapper);
    // O __TypeId__ do produtor aponta para classes de outro serviço: vale o tipo do listener.
    conversor.setAlwaysConvertToInferredType(true);
    return conversor;
  }

  @Bean
  PublicadorMensagens publicadorMensagens(
      RabbitTemplate rabbit,
      @Value("${videonet.mensageria.exchange-comandos}") String exchangeComandos,
      @Value("${videonet.mensageria.fila-processar}") String filaProcessar,
      @Value("${videonet.mensageria.exchange-notificacoes}") String exchangeNotificacoes,
      @Value("${videonet.mensageria.fila-notificacao}") String filaNotificacao,
      @Value("${videonet.mensageria.espera-confirmacao}") Duration esperaConfirmacao) {
    return new PublicadorRabbit(
        rabbit,
        new PublicadorRabbit.Destinos(
            exchangeComandos, filaProcessar, exchangeNotificacoes, filaNotificacao),
        esperaConfirmacao);
  }

  @Bean
  Declarables topologia(
      @Value("${videonet.mensageria.exchange-dlx}") String dlx,
      @Value("${videonet.mensageria.exchange-comandos}") String exchangeComandos,
      @Value("${videonet.mensageria.fila-processar}") String filaProcessar,
      @Value("${videonet.mensageria.exchange-eventos}") String exchangeEventos,
      @Value("${videonet.mensageria.fila-eventos}") String filaEventos,
      @Value("${videonet.mensageria.exchange-notificacoes}") String exchangeNotificacoes,
      @Value("${videonet.mensageria.fila-notificacao}") String filaNotificacao) {
    DirectExchange deadLetter = new DirectExchange(dlx, true, false);
    List<Declarable> itens = new ArrayList<>(List.of(deadLetter));
    adicionar(itens, deadLetter, new DirectExchange(exchangeComandos, true, false), filaProcessar);
    adicionar(itens, deadLetter, new DirectExchange(exchangeEventos, true, false), filaEventos);
    adicionar(
        itens, deadLetter, new DirectExchange(exchangeNotificacoes, true, false), filaNotificacao);
    return new Declarables(itens);
  }

  private static void adicionar(
      List<Declarable> itens, DirectExchange dlx, DirectExchange exchange, String fila) {
    String filaDlq = fila + ".dlq";
    Queue principal =
        new Queue(
            fila,
            true,
            false,
            false,
            Map.of(
                "x-queue-type",
                "classic",
                "x-dead-letter-exchange",
                dlx.getName(),
                "x-dead-letter-routing-key",
                filaDlq));
    Queue dlq = new Queue(filaDlq, true, false, false, Map.of("x-queue-type", "classic"));
    itens.add(exchange);
    itens.add(principal);
    itens.add(dlq);
    itens.add(BindingBuilder.bind(principal).to(exchange).with(fila));
    itens.add(BindingBuilder.bind(dlq).to(dlx).with(filaDlq));
  }
}
