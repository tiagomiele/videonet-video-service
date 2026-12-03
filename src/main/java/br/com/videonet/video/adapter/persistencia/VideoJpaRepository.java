package br.com.videonet.video.adapter.persistencia;

import br.com.videonet.video.domain.video.StatusVideo;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface VideoJpaRepository extends JpaRepository<VideoEntity, UUID> {

  List<VideoEntity> findByUsuarioIdOrderByCriadoEmDesc(String usuarioId);

  @Modifying(flushAutomatically = true, clearAutomatically = true)
  @Query(
      """
      update VideoEntity v
         set v.status = :status,
             v.tamanhoBytes = :tamanhoBytes,
             v.objetoZip = :objetoZip,
             v.quantidadeFrames = :quantidadeFrames,
             v.motivoErro = :motivoErro,
             v.atualizadoEm = :atualizadoEm
       where v.id = :id
         and v.status = :statusAnterior
      """)
  @SuppressWarnings("java:S107")
  int atualizarSeStatus(
      @Param("id") UUID id,
      @Param("statusAnterior") StatusVideo statusAnterior,
      @Param("status") StatusVideo status,
      @Param("tamanhoBytes") long tamanhoBytes,
      @Param("objetoZip") String objetoZip,
      @Param("quantidadeFrames") Integer quantidadeFrames,
      @Param("motivoErro") String motivoErro,
      @Param("atualizadoEm") Instant atualizadoEm);
}
