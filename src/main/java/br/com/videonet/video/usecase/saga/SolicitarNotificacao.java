package br.com.videonet.video.usecase.saga;

import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.NotificacaoErroPayload;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;

/** Pede ao Auth Service o e-mail de erro ao dono do vídeo ({@code video.notificar.erro}). */
public class SolicitarNotificacao {

  private final PublicadorMensagens publicador;

  public SolicitarNotificacao(PublicadorMensagens publicador) {
    this.publicador = publicador;
  }

  public void executar(Video video, String correlationId) {
    publicador.enviarNotificacao(
        Mensagem.nova(
            NotificacaoErroPayload.TIPO,
            correlationId,
            new NotificacaoErroPayload(
                video.id().toString(),
                video.dono().usuarioId(),
                video.dono().email(),
                video.arquivo().nome(),
                video.processamento().motivoErro())));
  }
}
