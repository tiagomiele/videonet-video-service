package br.com.videonet.video.adapter.armazenamento;

import br.com.videonet.video.usecase.video.ArmazenamentoVideos;
import br.com.videonet.video.usecase.video.FalhaArmazenamentoException;
import br.com.videonet.video.usecase.video.UrlAssinada;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.OptionalLong;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.model.NoSuchKeyException;
import software.amazon.awssdk.services.s3.model.S3Exception;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;
import software.amazon.awssdk.services.s3.presigner.model.PresignedGetObjectRequest;
import software.amazon.awssdk.services.s3.presigner.model.PresignedPutObjectRequest;

/**
 * Armazenamento pela API S3 (MinIO local, S3 na AWS). As URLs assinadas saem do {@code presigner},
 * configurado com o endereço que o navegador alcança; o resto usa o endereço interno.
 */
public class ArmazenamentoS3 implements ArmazenamentoVideos {

  private static final int NAO_ENCONTRADO = 404;

  private final S3Client s3;
  private final S3Presigner presigner;
  private final String bucketVideos;
  private final String bucketZips;

  public ArmazenamentoS3(
      S3Client s3, S3Presigner presigner, String bucketVideos, String bucketZips) {
    this.s3 = s3;
    this.presigner = presigner;
    this.bucketVideos = bucketVideos;
    this.bucketZips = bucketZips;
  }

  @Override
  public UrlAssinada urlParaEnvio(String objetoVideo, long tamanhoBytes, Duration validade) {
    try {
      PresignedPutObjectRequest assinada =
          presigner.presignPutObject(
              p ->
                  p.signatureDuration(validade)
                      .putObjectRequest(
                          r ->
                              r.bucket(bucketVideos).key(objetoVideo).contentLength(tamanhoBytes)));
      return new UrlAssinada(assinada.url().toString(), assinada.expiration());
    } catch (SdkException e) {
      throw new FalhaArmazenamentoException("não foi possível gerar a URL de envio", e);
    }
  }

  @Override
  public OptionalLong tamanhoDoVideo(String objetoVideo) {
    try {
      return OptionalLong.of(
          s3.headObject(r -> r.bucket(bucketVideos).key(objetoVideo)).contentLength());
    } catch (NoSuchKeyException e) {
      return OptionalLong.empty();
    } catch (S3Exception e) {
      if (e.statusCode() == NAO_ENCONTRADO) {
        return OptionalLong.empty();
      }
      throw new FalhaArmazenamentoException("não foi possível consultar o vídeo enviado", e);
    } catch (SdkException e) {
      throw new FalhaArmazenamentoException("não foi possível consultar o vídeo enviado", e);
    }
  }

  @Override
  public void removerVideo(String objetoVideo) {
    try {
      s3.deleteObject(r -> r.bucket(bucketVideos).key(objetoVideo));
    } catch (SdkException e) {
      throw new FalhaArmazenamentoException("não foi possível remover o vídeo", e);
    }
  }

  @Override
  public UrlAssinada urlParaDownload(String objetoZip, String nomeDownload, Duration validade) {
    try {
      PresignedGetObjectRequest assinada =
          presigner.presignGetObject(
              p ->
                  p.signatureDuration(validade)
                      .getObjectRequest(
                          r ->
                              r.bucket(bucketZips)
                                  .key(objetoZip)
                                  .responseContentType("application/zip")
                                  .responseContentDisposition(contentDisposition(nomeDownload))));
      return new UrlAssinada(assinada.url().toString(), assinada.expiration());
    } catch (SdkException e) {
      throw new FalhaArmazenamentoException("não foi possível gerar o link de download", e);
    }
  }

  /** {@code filename} só com ASCII seguro e {@code filename*} com o nome original (RFC 6266). */
  static String contentDisposition(String nome) {
    StringBuilder ascii = new StringBuilder(nome.length());
    nome.chars()
        .forEach(
            c ->
                ascii.append(
                    c < 128 && (Character.isLetterOrDigit(c) || c == '.' || c == '-' || c == '_')
                        ? (char) c
                        : '_'));
    String codificado = URLEncoder.encode(nome, StandardCharsets.UTF_8).replace("+", "%20");
    return "attachment; filename=\"" + ascii + "\"; filename*=UTF-8''" + codificado;
  }
}
