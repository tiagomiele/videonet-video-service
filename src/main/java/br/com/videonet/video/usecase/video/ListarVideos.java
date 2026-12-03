package br.com.videonet.video.usecase.video;

import java.util.List;
import java.util.UUID;

/** Lista (com cache) e detalha os vídeos do usuário. */
public class ListarVideos {

  private final VideoRepositorio repositorio;
  private final CacheVideos cache;

  public ListarVideos(VideoRepositorio repositorio, CacheVideos cache) {
    this.repositorio = repositorio;
    this.cache = cache;
  }

  public List<ResumoVideo> doUsuario(String usuarioId) {
    return cache
        .buscar(usuarioId)
        .orElseGet(
            () -> {
              List<ResumoVideo> videos =
                  repositorio.listarDoUsuario(usuarioId).stream().map(ResumoVideo::de).toList();
              cache.guardar(usuarioId, videos);
              return videos;
            });
  }

  public ResumoVideo detalhar(UUID videoId, String usuarioId) {
    return ResumoVideo.de(BuscaVideos.doUsuario(repositorio, videoId, usuarioId));
  }
}
