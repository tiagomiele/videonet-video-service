package br.com.videonet.video.adapter.persistencia;

import br.com.videonet.video.domain.video.ArquivoVideo;
import br.com.videonet.video.domain.video.Dono;
import br.com.videonet.video.domain.video.Processamento;
import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "videos")
public class VideoEntity {

  @Id private UUID id;

  @Column(name = "usuario_id", nullable = false, length = 64)
  private String usuarioId;

  @Column(name = "email_usuario", nullable = false, length = 254)
  private String emailUsuario;

  @Column(name = "nome_usuario", length = 120)
  private String nomeUsuario;

  @Column(name = "nome_arquivo", nullable = false, length = 255)
  private String nomeArquivo;

  @Column(name = "tamanho_bytes", nullable = false)
  private long tamanhoBytes;

  @Enumerated(EnumType.STRING)
  @Column(nullable = false, length = 20)
  private StatusVideo status;

  @Column(name = "objeto_zip", length = 300)
  private String objetoZip;

  @Column(name = "quantidade_frames")
  private Integer quantidadeFrames;

  @Column(name = "motivo_erro", length = 500)
  private String motivoErro;

  @Column(name = "criado_em", nullable = false)
  private Instant criadoEm;

  @Column(name = "atualizado_em", nullable = false)
  private Instant atualizadoEm;

  protected VideoEntity() {}

  static VideoEntity de(Video video) {
    VideoEntity e = new VideoEntity();
    e.id = video.id();
    e.usuarioId = video.dono().usuarioId();
    e.emailUsuario = video.dono().email();
    e.nomeUsuario = video.dono().nome();
    e.nomeArquivo = video.arquivo().nome();
    e.tamanhoBytes = video.arquivo().tamanhoBytes();
    e.status = video.status();
    e.objetoZip = video.processamento().objetoZip();
    e.quantidadeFrames = video.processamento().quantidadeFrames();
    e.motivoErro = video.processamento().motivoErro();
    e.criadoEm = video.criadoEm();
    e.atualizadoEm = video.atualizadoEm();
    return e;
  }

  Video paraDominio() {
    return Video.reconstituir(
        id,
        new Dono(usuarioId, emailUsuario, nomeUsuario),
        new ArquivoVideo(nomeArquivo, tamanhoBytes),
        status,
        new Processamento(objetoZip, quantidadeFrames, motivoErro),
        criadoEm,
        atualizadoEm);
  }
}
