package br.com.videonet.video.usecase.saga;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.EventoProcessamentoPayload;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.RegistroMensagensProcessadas;
import br.com.videonet.video.usecase.video.CacheVideos;
import br.com.videonet.video.usecase.video.Transacao;
import br.com.videonet.video.usecase.video.VideoRepositorio;
import java.time.Clock;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Passo de orquestração da Saga: aplica ao vídeo os eventos do Processor e, na falha, pede a
 * notificação. O registro do {@code messageId}, a mudança de status e a notificação ficam na mesma
 * transação.
 */
public class TratarEventoProcessamento {

  public enum Resultado {
    APLICADO,
    REPETIDO,
    VIDEO_DESCONHECIDO,
    FORA_DE_ORDEM
  }

  private final VideoRepositorio repositorio;
  private final RegistroMensagensProcessadas registro;
  private final SolicitarNotificacao solicitarNotificacao;
  private final CacheVideos cache;
  private final Transacao transacao;
  private final Clock relogio;

  public TratarEventoProcessamento(
      VideoRepositorio repositorio,
      RegistroMensagensProcessadas registro,
      SolicitarNotificacao solicitarNotificacao,
      CacheVideos cache,
      Transacao transacao,
      Clock relogio) {
    this.repositorio = repositorio;
    this.registro = registro;
    this.solicitarNotificacao = solicitarNotificacao;
    this.cache = cache;
    this.transacao = transacao;
    this.relogio = relogio;
  }

  public Resultado executar(Mensagem<EventoProcessamentoPayload> evento) {
    String tipo = evento.tipo();
    if (!tipo.equals(EventoProcessamentoPayload.INICIADO)
        && !tipo.equals(EventoProcessamentoPayload.CONCLUIDO)
        && !tipo.equals(EventoProcessamentoPayload.FALHOU)) {
      throw new IllegalArgumentException("tipo de evento não suportado: " + tipo);
    }
    UUID videoId = UUID.fromString(evento.payload().videoId());
    Tratamento tratamento = transacao.executar(() -> tratar(videoId, evento));
    tratamento.usuarioAfetado().ifPresent(cache::invalidar);
    return tratamento.resultado();
  }

  private Tratamento tratar(UUID videoId, Mensagem<EventoProcessamentoPayload> evento) {
    if (!registro.registrarSeNova(evento.messageId())) {
      return Tratamento.sem(Resultado.REPETIDO);
    }
    Optional<Video> encontrado = repositorio.buscarPorId(videoId);
    if (encontrado.isEmpty()) {
      return Tratamento.sem(Resultado.VIDEO_DESCONHECIDO);
    }
    Video video = encontrado.get();
    StatusVideo anterior = video.status();
    if (anterior == StatusVideo.AGUARDANDO_UPLOAD) {
      throw new EventoAntesDaConfirmacaoException(videoId.toString());
    }
    if (!aplicar(video, evento.tipo(), evento.payload(), relogio.instant())) {
      return Tratamento.sem(Resultado.FORA_DE_ORDEM);
    }
    if (!repositorio.atualizar(video, anterior)) {
      throw new AlteracaoConcorrenteException(videoId.toString());
    }
    if (video.status() == StatusVideo.ERRO) {
      solicitarNotificacao.executar(video, evento.correlationId());
    }
    return new Tratamento(Resultado.APLICADO, Optional.of(video.dono().usuarioId()));
  }

  private static boolean aplicar(
      Video video, String tipo, EventoProcessamentoPayload payload, Instant agora) {
    return switch (tipo) {
      case EventoProcessamentoPayload.INICIADO -> video.iniciarProcessamento(agora);
      case EventoProcessamentoPayload.CONCLUIDO ->
          video.concluir(
              payload.objetoZip(),
              payload.quantidadeFrames() == null ? 0 : payload.quantidadeFrames(),
              agora);
      default -> video.falhar(payload.motivo(), agora);
    };
  }

  private record Tratamento(Resultado resultado, Optional<String> usuarioAfetado) {
    static Tratamento sem(Resultado resultado) {
      return new Tratamento(resultado, Optional.empty());
    }
  }
}
