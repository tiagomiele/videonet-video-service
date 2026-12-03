package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.Video;
import java.util.UUID;

/** Busca um vídeo garantindo que ele pertence ao usuário. */
final class BuscaVideos {

  private BuscaVideos() {}

  static Video doUsuario(VideoRepositorio repositorio, UUID videoId, String usuarioId) {
    return repositorio
        .buscarPorId(videoId)
        .filter(v -> v.pertenceA(usuarioId))
        .orElseThrow(VideoNaoEncontradoException::new);
  }
}
