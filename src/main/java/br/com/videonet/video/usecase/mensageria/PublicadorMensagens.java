package br.com.videonet.video.usecase.mensageria;

/**
 * Publica no broker e só retorna depois da confirmação dele; se não houver confirmação, lança
 * {@link FalhaPublicacaoException}.
 */
public interface PublicadorMensagens {

  void enviarComando(Mensagem<ProcessarVideoPayload> comando);

  void enviarNotificacao(Mensagem<NotificacaoErroPayload> notificacao);
}
