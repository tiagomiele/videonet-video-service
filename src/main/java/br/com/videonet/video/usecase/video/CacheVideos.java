package br.com.videonet.video.usecase.video;

import java.util.List;
import java.util.Optional;

/**
 * Cache da lista de vídeos de cada usuário. Falhas do cache não podem derrubar a consulta: a
 * implementação deve se comportar como cache vazio.
 */
public interface CacheVideos {

  Optional<List<ResumoVideo>> buscar(String usuarioId);

  void guardar(String usuarioId, List<ResumoVideo> videos);

  void invalidar(String usuarioId);
}
