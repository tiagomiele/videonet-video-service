package br.com.videonet.video.adapter.persistencia;

import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.video.VideoRepositorio;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class VideoRepositorioJpa implements VideoRepositorio {

  private final VideoJpaRepository jpa;

  public VideoRepositorioJpa(VideoJpaRepository jpa) {
    this.jpa = jpa;
  }

  @Override
  @Transactional
  public void salvarNovo(Video video) {
    jpa.save(VideoEntity.de(video));
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Video> buscarPorId(UUID id) {
    return jpa.findById(id).map(VideoEntity::paraDominio);
  }

  @Override
  @Transactional(readOnly = true)
  public List<Video> listarDoUsuario(String usuarioId) {
    return jpa.findByUsuarioIdOrderByCriadoEmDesc(usuarioId).stream()
        .map(VideoEntity::paraDominio)
        .toList();
  }

  @Override
  @Transactional
  public boolean atualizar(Video video, StatusVideo statusAnterior) {
    return jpa.atualizarSeStatus(
            video.id(),
            statusAnterior,
            video.status(),
            video.arquivo().tamanhoBytes(),
            video.processamento().objetoZip(),
            video.processamento().quantidadeFrames(),
            video.processamento().motivoErro(),
            video.atualizadoEm())
        == 1;
  }
}
