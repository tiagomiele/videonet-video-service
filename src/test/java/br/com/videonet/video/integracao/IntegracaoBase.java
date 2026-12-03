package br.com.videonet.video.integracao;

import org.springframework.boot.test.autoconfigure.actuate.observability.AutoConfigureObservability;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.springframework.test.context.TestPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.MinIOContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.RabbitMQContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Contexto Spring com PostgreSQL, RabbitMQ, Redis e MinIO reais (Testcontainers), compartilhado. O
 * Auth Service é simulado por {@link Tokens}.
 */
@AutoConfigureObservability
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@Import(IntegracaoBase.Containers.class)
@TestPropertySource(
    properties = {
      "spring.flyway.create-schemas=true",
      "spring.rabbitmq.listener.simple.retry.initial-interval=100ms",
      "spring.rabbitmq.listener.simple.retry.max-interval=200ms",
      "videonet.upload.tamanho-maximo=1MB",
      "videonet.armazenamento.bucket-videos=videos-teste",
      "videonet.armazenamento.bucket-zips=zips-teste"
    })
public abstract class IntegracaoBase {

  public static final String BUCKET_VIDEOS = "videos-teste";
  public static final String BUCKET_ZIPS = "zips-teste";

  @TestConfiguration(proxyBeanMethods = false)
  static class Containers {

    @Bean
    @ServiceConnection
    PostgreSQLContainer<?> postgres() {
      return new PostgreSQLContainer<>("postgres:16.16-alpine");
    }

    @Bean
    @ServiceConnection
    RabbitMQContainer rabbit() {
      return new RabbitMQContainer("rabbitmq:3.13-management-alpine");
    }

    @Bean
    @ServiceConnection(name = "redis")
    GenericContainer<?> redis() {
      return new GenericContainer<>("redis:7.4.12-alpine").withExposedPorts(6379);
    }

    @Bean
    MinIOContainer minio() {
      return new MinIOContainer(
          DockerImageName.parse("pgsty/minio:RELEASE.2026-08-04T00-00-00Z")
              .asCompatibleSubstituteFor("minio/minio"));
    }

    @Bean
    DynamicPropertyRegistrar propriedades(MinIOContainer minio) {
      return registro -> {
        registro.add("videonet.armazenamento.url", minio::getS3URL);
        registro.add("videonet.armazenamento.url-publica", minio::getS3URL);
        registro.add("videonet.armazenamento.access-key", minio::getUserName);
        registro.add("videonet.armazenamento.secret-key", minio::getPassword);
        registro.add("videonet.jwt.jwks-url", Tokens::jwksUrl);
      };
    }
  }
}
