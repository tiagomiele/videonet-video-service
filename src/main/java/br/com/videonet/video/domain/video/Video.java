package br.com.videonet.video.domain.video;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Vídeo de um usuário e o estado dele na Saga de processamento. As transições devolvem {@code
 * false} (sem alterar nada) quando não são válidas a partir do status atual.
 */
public final class Video {

  private final UUID id;
  private final Dono dono;
  private final Instant criadoEm;
  private ArquivoVideo arquivo;
  private StatusVideo status;
  private Processamento processamento;
  private Instant atualizadoEm;

  private Video(
      UUID id,
      Dono dono,
      ArquivoVideo arquivo,
      StatusVideo status,
      Processamento processamento,
      Instant criadoEm,
      Instant atualizadoEm) {
    this.id = Objects.requireNonNull(id, "id é obrigatório");
    this.dono = Objects.requireNonNull(dono, "dono é obrigatório");
    this.arquivo = Objects.requireNonNull(arquivo, "arquivo é obrigatório");
    this.status = Objects.requireNonNull(status, "status é obrigatório");
    this.processamento = Objects.requireNonNull(processamento, "processamento é obrigatório");
    this.criadoEm = Objects.requireNonNull(criadoEm, "criadoEm é obrigatório");
    this.atualizadoEm = Objects.requireNonNull(atualizadoEm, "atualizadoEm é obrigatório");
  }

  public static Video novo(UUID id, Dono dono, ArquivoVideo arquivo, Instant agora) {
    return new Video(
        id, dono, arquivo, StatusVideo.AGUARDANDO_UPLOAD, Processamento.pendente(), agora, agora);
  }

  /** Recria um vídeo já existente (persistência). */
  @SuppressWarnings("java:S107")
  public static Video reconstituir(
      UUID id,
      Dono dono,
      ArquivoVideo arquivo,
      StatusVideo status,
      Processamento processamento,
      Instant criadoEm,
      Instant atualizadoEm) {
    return new Video(id, dono, arquivo, status, processamento, criadoEm, atualizadoEm);
  }

  /** Upload recebido: grava o tamanho real do arquivo e coloca o vídeo na fila. */
  public boolean colocarNaFila(long tamanhoRecebido, Instant agora) {
    if (!mudarPara(StatusVideo.NA_FILA, agora)) {
      return false;
    }
    arquivo = arquivo.comTamanho(tamanhoRecebido);
    return true;
  }

  public boolean iniciarProcessamento(Instant agora) {
    return mudarPara(StatusVideo.PROCESSANDO, agora);
  }

  public boolean concluir(String objetoZip, int quantidadeFrames, Instant agora) {
    Processamento resultado = Processamento.concluido(objetoZip, quantidadeFrames);
    if (!mudarPara(StatusVideo.CONCLUIDO, agora)) {
      return false;
    }
    processamento = resultado;
    return true;
  }

  public boolean falhar(String motivo, Instant agora) {
    if (!mudarPara(StatusVideo.ERRO, agora)) {
      return false;
    }
    processamento = Processamento.falhou(motivo);
    return true;
  }

  public boolean pertenceA(String usuarioId) {
    return dono.usuarioId().equals(usuarioId);
  }

  /** Chave do vídeo no bucket: {@code videos/<usuario>/<video>.<extensão>}. */
  public String objetoVideo() {
    return "videos/" + dono.usuarioId() + "/" + id + "." + arquivo.extensao();
  }

  private boolean mudarPara(StatusVideo destino, Instant agora) {
    if (!status.podeIrPara(destino)) {
      return false;
    }
    status = destino;
    atualizadoEm = agora;
    return true;
  }

  public UUID id() {
    return id;
  }

  public Dono dono() {
    return dono;
  }

  public ArquivoVideo arquivo() {
    return arquivo;
  }

  public StatusVideo status() {
    return status;
  }

  public Processamento processamento() {
    return processamento;
  }

  public Instant criadoEm() {
    return criadoEm;
  }

  public Instant atualizadoEm() {
    return atualizadoEm;
  }
}
