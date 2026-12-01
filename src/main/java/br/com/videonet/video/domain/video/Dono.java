package br.com.videonet.video.domain.video;

/** Usuário dono do vídeo, como veio no token: id ({@code sub}), e-mail e nome. */
public record Dono(String usuarioId, String email, String nome) {

  public Dono {
    if (usuarioId == null || usuarioId.isBlank()) {
      throw new RegraDeNegocioException("usuário é obrigatório");
    }
    if (email == null || email.isBlank()) {
      throw new RegraDeNegocioException("e-mail do usuário é obrigatório");
    }
  }
}
