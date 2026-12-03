package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VideoRepositorio {

  void salvarNovo(Video video);

  Optional<Video> buscarPorId(UUID id);

  /** Vídeos do usuário, do mais recente para o mais antigo. */
  List<Video> listarDoUsuario(String usuarioId);

  /**
   * Grava o novo estado do vídeo só se, no banco, ele ainda estiver em {@code statusAnterior}.
   *
   * @return {@code false} se outra operação mudou o status antes (nada é gravado)
   */
  boolean atualizar(Video video, StatusVideo statusAnterior);
}
