package br.com.videonet.video.adapter.mensageria;

import br.com.videonet.video.adapter.web.CorrelationIdFilter;
import br.com.videonet.video.usecase.mensageria.EventoProcessamentoPayload;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.saga.TratarEventoProcessamento;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consome {@code video.eventos}. O ack só acontece quando o tratamento termina sem erro; as falhas
 * passam pelo retry do listener e, esgotadas as tentativas, a mensagem vai para a DLQ.
 */
@Component
public class EventosProcessamentoListener {

  private static final Logger LOG = LoggerFactory.getLogger(EventosProcessamentoListener.class);

  private final TratarEventoProcessamento tratarEvento;

  public EventosProcessamentoListener(TratarEventoProcessamento tratarEvento) {
    this.tratarEvento = tratarEvento;
  }

  @RabbitListener(
      queues = "${videonet.mensageria.fila-eventos}",
      concurrency = "${videonet.mensageria.consumidores-eventos}")
  public void receber(Mensagem<EventoProcessamentoPayload> evento) {
    MDC.put(CorrelationIdFilter.MDC_KEY, evento.correlationId());
    try {
      TratarEventoProcessamento.Resultado resultado = tratarEvento.executar(evento);
      LOG.info(
          "Evento {} do vídeo {}: {} (messageId={})",
          evento.tipo(),
          evento.payload().videoId(),
          resultado,
          evento.messageId());
    } finally {
      MDC.remove(CorrelationIdFilter.MDC_KEY);
    }
  }
}
