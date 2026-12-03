package br.com.videonet.video.usecase.saga;

import static br.com.videonet.video.usecase.video.Fakes.AGORA;
import static br.com.videonet.video.usecase.video.Fakes.MARIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.EventoProcessamentoPayload;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.NotificacaoErroPayload;
import br.com.videonet.video.usecase.saga.TratarEventoProcessamento.Resultado;
import br.com.videonet.video.usecase.video.Fakes;
import java.time.Clock;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class TratarEventoProcessamentoTest {

  private final Fakes.Repositorio repositorio = new Fakes.Repositorio();
  private final Fakes.Registro registro = new Fakes.Registro();
  private final Fakes.Publicador publicador = new Fakes.Publicador();
  private final Fakes.Cache cache = new Fakes.Cache();
  private final TratarEventoProcessamento tratar =
      new TratarEventoProcessamento(
          repositorio,
          registro,
          new SolicitarNotificacao(publicador),
          cache,
          new Fakes.TransacaoDireta(),
          Clock.fixed(AGORA.plusSeconds(30), ZoneOffset.UTC));

  private Video video;

  @BeforeEach
  void videoNaFila() {
    video = Fakes.videoNovo(MARIA);
    video.colocarNaFila(1000, AGORA);
    repositorio.salvarNovo(video);
  }

  private Mensagem<EventoProcessamentoPayload> evento(
      String tipo, String objetoZip, Integer frames, String motivo) {
    return Mensagem.nova(
        tipo,
        video.id().toString(),
        new EventoProcessamentoPayload(video.id().toString(), objetoZip, frames, motivo));
  }

  private StatusVideo status() {
    return repositorio.noBanco(video.id()).status();
  }

  @Test
  void iniciadoEConcluido() {
    assertThat(tratar.executar(evento(EventoProcessamentoPayload.INICIADO, null, null, null)))
        .isEqualTo(Resultado.APLICADO);
    assertThat(status()).isEqualTo(StatusVideo.PROCESSANDO);

    assertThat(tratar.executar(evento(EventoProcessamentoPayload.CONCLUIDO, "zips/a.zip", 7, null)))
        .isEqualTo(Resultado.APLICADO);
    Video atual = repositorio.noBanco(video.id());
    assertThat(atual.status()).isEqualTo(StatusVideo.CONCLUIDO);
    assertThat(atual.processamento().quantidadeFrames()).isEqualTo(7);
    assertThat(atual.atualizadoEm()).isEqualTo(AGORA.plusSeconds(30));
    assertThat(cache.invalidados).containsExactly(MARIA.usuarioId(), MARIA.usuarioId());
    assertThat(publicador.notificacoes).isEmpty();
  }

  @Test
  void concluidoSemFramesInformadosGravaZero() {
    tratar.executar(evento(EventoProcessamentoPayload.CONCLUIDO, "zips/a.zip", null, null));
    assertThat(repositorio.noBanco(video.id()).processamento().quantidadeFrames()).isZero();
  }

  @Test
  void falhaMudaParaErroESolicitaNotificacao() {
    Mensagem<EventoProcessamentoPayload> falhou =
        evento(EventoProcessamentoPayload.FALHOU, null, null, "ffmpeg: arquivo corrompido");

    assertThat(tratar.executar(falhou)).isEqualTo(Resultado.APLICADO);

    assertThat(status()).isEqualTo(StatusVideo.ERRO);
    Mensagem<NotificacaoErroPayload> notificacao = publicador.notificacoes.get(0);
    assertThat(notificacao.tipo()).isEqualTo(NotificacaoErroPayload.TIPO);
    assertThat(notificacao.correlationId()).isEqualTo(falhou.correlationId());
    assertThat(notificacao.payload())
        .isEqualTo(
            new NotificacaoErroPayload(
                video.id().toString(),
                MARIA.usuarioId(),
                MARIA.email(),
                "aula.mp4",
                "ffmpeg: arquivo corrompido"));
  }

  @Test
  void mensagemRepetidaEEventoForaDeOrdemSaoIgnorados() {
    Mensagem<EventoProcessamentoPayload> concluido =
        evento(EventoProcessamentoPayload.CONCLUIDO, "zips/a.zip", 3, null);
    tratar.executar(concluido);

    assertThat(tratar.executar(concluido)).isEqualTo(Resultado.REPETIDO);
    assertThat(tratar.executar(evento(EventoProcessamentoPayload.INICIADO, null, null, null)))
        .isEqualTo(Resultado.FORA_DE_ORDEM);
    assertThat(tratar.executar(evento(EventoProcessamentoPayload.FALHOU, null, null, "x")))
        .isEqualTo(Resultado.FORA_DE_ORDEM);
    assertThat(status()).isEqualTo(StatusVideo.CONCLUIDO);
    assertThat(publicador.notificacoes).isEmpty();
  }

  @Test
  void eventoAntesDoCommitDaConfirmacaoPedeNovaTentativa() {
    Video aguardando = Fakes.videoNovo(MARIA);
    repositorio.salvarNovo(aguardando);
    Mensagem<EventoProcessamentoPayload> concluido =
        Mensagem.nova(
            EventoProcessamentoPayload.CONCLUIDO,
            aguardando.id().toString(),
            new EventoProcessamentoPayload(aguardando.id().toString(), "zips/a.zip", 1, null));
    assertThatThrownBy(() -> tratar.executar(concluido))
        .isInstanceOf(EventoAntesDaConfirmacaoException.class);
    assertThat(repositorio.noBanco(aguardando.id()).status())
        .isEqualTo(StatusVideo.AGUARDANDO_UPLOAD);
  }

  @Test
  void videoDesconhecidoEhIgnorado() {
    Mensagem<EventoProcessamentoPayload> evento =
        Mensagem.nova(
            EventoProcessamentoPayload.INICIADO,
            "c",
            new EventoProcessamentoPayload(UUID.randomUUID().toString(), null, null, null));
    assertThat(tratar.executar(evento)).isEqualTo(Resultado.VIDEO_DESCONHECIDO);
    assertThat(cache.invalidados).isEmpty();
  }

  @Test
  void alteracaoConcorrentePedeNovaTentativa() {
    repositorio.simularConcorrencia = true;
    Mensagem<EventoProcessamentoPayload> iniciado =
        evento(EventoProcessamentoPayload.INICIADO, null, null, null);
    assertThatThrownBy(() -> tratar.executar(iniciado))
        .isInstanceOf(AlteracaoConcorrenteException.class);
  }

  @Test
  void tipoOuVideoIdInvalidosSaoRecusados() {
    Mensagem<EventoProcessamentoPayload> desconhecido =
        evento("video.processamento.pausado", null, null, null);
    assertThatThrownBy(() -> tratar.executar(desconhecido))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("não suportado");
    Mensagem<EventoProcessamentoPayload> idInvalido =
        Mensagem.nova(
            EventoProcessamentoPayload.INICIADO,
            "c",
            new EventoProcessamentoPayload("nao-e-uuid", null, null, null));
    assertThatThrownBy(() -> tratar.executar(idInvalido))
        .isInstanceOf(IllegalArgumentException.class);
    assertThat(registro.ids).isEmpty();
  }
}
