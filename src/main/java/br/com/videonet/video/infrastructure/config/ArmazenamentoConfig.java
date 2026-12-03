package br.com.videonet.video.infrastructure.config;

import br.com.videonet.video.adapter.armazenamento.ArmazenamentoS3;
import br.com.videonet.video.usecase.video.ArmazenamentoVideos;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import software.amazon.awssdk.auth.credentials.AwsBasicCredentials;
import software.amazon.awssdk.auth.credentials.StaticCredentialsProvider;
import software.amazon.awssdk.core.checksums.RequestChecksumCalculation;
import software.amazon.awssdk.core.checksums.ResponseChecksumValidation;
import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.s3.S3Client;
import software.amazon.awssdk.services.s3.S3Configuration;
import software.amazon.awssdk.services.s3.presigner.S3Presigner;

@Configuration
@EnableConfigurationProperties(ArmazenamentoConfig.Propriedades.class)
public class ArmazenamentoConfig {

  /**
   * {@code url} é o endereço interno (rede Docker); {@code urlPublica} é o que o navegador alcança
   * e entra na assinatura das URLs pré-assinadas.
   */
  @ConfigurationProperties("videonet.armazenamento")
  public record Propriedades(
      URI url,
      URI urlPublica,
      String regiao,
      String accessKey,
      String secretKey,
      String bucketVideos,
      String bucketZips) {}

  @Bean(destroyMethod = "close")
  S3Client s3Client(Propriedades p) {
    return S3Client.builder()
        .endpointOverride(p.url())
        .region(Region.of(p.regiao()))
        .credentialsProvider(credenciais(p))
        .forcePathStyle(true)
        .requestChecksumCalculation(RequestChecksumCalculation.WHEN_REQUIRED)
        .responseChecksumValidation(ResponseChecksumValidation.WHEN_REQUIRED)
        .build();
  }

  @Bean(destroyMethod = "close")
  S3Presigner s3Presigner(Propriedades p) {
    return S3Presigner.builder()
        .endpointOverride(p.urlPublica())
        .region(Region.of(p.regiao()))
        .credentialsProvider(credenciais(p))
        .serviceConfiguration(S3Configuration.builder().pathStyleAccessEnabled(true).build())
        .build();
  }

  @Bean
  ArmazenamentoVideos armazenamentoVideos(S3Client s3, S3Presigner presigner, Propriedades p) {
    return new ArmazenamentoS3(s3, presigner, p.bucketVideos(), p.bucketZips());
  }

  private static StaticCredentialsProvider credenciais(Propriedades p) {
    return StaticCredentialsProvider.create(
        AwsBasicCredentials.create(p.accessKey(), p.secretKey()));
  }
}
