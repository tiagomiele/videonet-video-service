package br.com.videonet.video.usecase.video;

import java.time.Duration;
import java.util.OptionalLong;

/** Armazenamento de objetos (MinIO local, S3 na AWS). */
public interface ArmazenamentoVideos {

  /** URL para o navegador enviar o vídeo direto ao armazenamento (HTTP PUT). */
  /** A URL só aceita um corpo com exatamente {@code tamanhoBytes} (Content-Length assinado). */
  UrlAssinada urlParaEnvio(String objetoVideo, long tamanhoBytes, Duration validade);

  /** Tamanho do vídeo enviado, ou vazio se ele ainda não chegou. */
  OptionalLong tamanhoDoVideo(String objetoVideo);

  void removerVideo(String objetoVideo);

  /** URL de download do ZIP, com o nome de arquivo sugerido ao navegador. */
  UrlAssinada urlParaDownload(String objetoZip, String nomeDownload, Duration validade);
}
