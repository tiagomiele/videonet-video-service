package br.com.videonet.video.integracao;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import software.amazon.awssdk.core.sync.RequestBody;
import software.amazon.awssdk.services.s3.S3Client;

class FluxoVideoTest extends IntegracaoBase {

  @Autowired private TestRestTemplate rest;
  @Autowired private RabbitTemplate rabbit;
  @Autowired private S3Client s3;
  @Autowired private ObjectMapper json;

  private final HttpClient http = HttpClient.newHttpClient();

  @BeforeAll
  static void criarBuckets(@Autowired S3Client s3) {
    for (String bucket : new String[] {BUCKET_VIDEOS, BUCKET_ZIPS}) {
      if (s3.listBuckets().buckets().stream().noneMatch(b -> b.name().equals(bucket))) {
        s3.createBucket(b -> b.bucket(bucket));
      }
    }
  }

  private ResponseEntity<JsonNode> chamar(
      HttpMethod metodo, String caminho, String token, Object corpo) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    if (token != null) {
      headers.setBearerAuth(token);
    }
    return rest.exchange(caminho, metodo, new HttpEntity<>(corpo, headers), JsonNode.class);
  }

  private String novoUsuario() {
    return UUID.randomUUID().toString();
  }

  /** Cria o vídeo, envia o arquivo pela URL assinada e confirma. Devolve o id. */
  private String enviarVideo(String token, byte[] conteudo) throws Exception {
    return enviarVideo(token, conteudo, conteudo.length);
  }

  /** O tamanho declarado pode mentir: a confirmação confere o tamanho real no armazenamento. */
  private String enviarVideo(String token, byte[] conteudo, long tamanhoDeclarado)
      throws Exception {
    ResponseEntity<JsonNode> criado =
        chamar(
            HttpMethod.POST,
            "/videos",
            token,
            Map.of("nomeArquivo", "Aula 1.mp4", "tamanhoBytes", tamanhoDeclarado));
    assertThat(criado.getStatusCode()).isEqualTo(HttpStatus.CREATED);
    assertThat(criado.getBody().get("status").asText()).isEqualTo("AGUARDANDO_UPLOAD");
    HttpResponse<String> put =
        http.send(
            HttpRequest.newBuilder(URI.create(criado.getBody().get("uploadUrl").asText()))
                .header("Content-Type", "video/mp4")
                .PUT(HttpRequest.BodyPublishers.ofByteArray(conteudo))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(put.statusCode()).isEqualTo(200);
    return criado.getBody().get("id").asText();
  }

  private int enviarComTamanhoDiferente(String token, long declarado, byte[] conteudo)
      throws Exception {
    JsonNode criado =
        chamar(
                HttpMethod.POST,
                "/videos",
                token,
                Map.of("nomeArquivo", "a.mp4", "tamanhoBytes", declarado))
            .getBody();
    return http.send(
            HttpRequest.newBuilder(URI.create(criado.get("uploadUrl").asText()))
                .PUT(HttpRequest.BodyPublishers.ofByteArray(conteudo))
                .build(),
            HttpResponse.BodyHandlers.ofString())
        .statusCode();
  }

  private void publicarEvento(String tipo, Map<String, Object> payload) throws Exception {
    Map<String, Object> envelope =
        Map.of(
            "messageId", UUID.randomUUID().toString(),
            "correlationId", payload.get("videoId"),
            "tipo", tipo,
            "ocorridoEm", Instant.now().toString(),
            "payload", payload);
    publicarBruto(json.writeValueAsBytes(envelope));
  }

  private void publicarBruto(byte[] corpo) {
    MessageProperties props = new MessageProperties();
    props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
    rabbit.send("videonet.eventos", "video.eventos", new Message(corpo, props));
  }

  private String status(String token, String id) {
    return chamar(HttpMethod.GET, "/videos/" + id, token, null).getBody().get("status").asText();
  }

  @Test
  void sagaDeSucessoAteODownload() throws Exception {
    String usuario = novoUsuario();
    String token = Tokens.para(usuario, "maria@exemplo.com");
    String id = enviarVideo(token, new byte[2048]);

    ResponseEntity<JsonNode> confirmado =
        chamar(HttpMethod.POST, "/videos/" + id + "/upload-concluido", token, null);
    assertThat(confirmado.getStatusCode()).isEqualTo(HttpStatus.ACCEPTED);
    assertThat(confirmado.getBody().get("status").asText()).isEqualTo("NA_FILA");
    assertThat(confirmado.getBody().get("tamanhoBytes").asLong()).isEqualTo(2048);

    Message comando = rabbit.receive("video.processar", 5000);
    assertThat(comando).isNotNull();
    JsonNode envelope = json.readTree(comando.getBody());
    assertThat(envelope.get("tipo").asText()).isEqualTo("video.processar");
    assertThat(envelope.get("correlationId").asText()).isEqualTo(id);
    assertThat(envelope.at("/payload/objetoVideo").asText())
        .isEqualTo("videos/" + usuario + "/" + id + ".mp4");
    assertThat(comando.getMessageProperties().getMessageId())
        .isEqualTo(envelope.get("messageId").asText());

    assertThat(chamar(HttpMethod.GET, "/videos", token, null).getBody()).hasSize(1);
    ResponseEntity<JsonNode> cedo =
        chamar(HttpMethod.GET, "/videos/" + id + "/download", token, null);
    assertThat(cedo.getStatusCode()).isEqualTo(HttpStatus.CONFLICT);

    publicarEvento("video.processamento.iniciado", Map.of("videoId", id));
    await().atMost(Duration.ofSeconds(10)).until(() -> status(token, id).equals("PROCESSANDO"));
    assertThat(
            chamar(HttpMethod.GET, "/videos", token, null).getBody().get(0).get("status").asText())
        .isEqualTo("PROCESSANDO");

    String objetoZip = "zips/" + usuario + "/" + id + ".zip";
    s3.putObject(b -> b.bucket(BUCKET_ZIPS).key(objetoZip), RequestBody.fromString("zip"));
    publicarEvento(
        "video.processamento.concluido",
        Map.of("videoId", id, "objetoZip", objetoZip, "quantidadeFrames", 42));
    await().atMost(Duration.ofSeconds(10)).until(() -> status(token, id).equals("CONCLUIDO"));

    JsonNode link = chamar(HttpMethod.GET, "/videos/" + id + "/download", token, null).getBody();
    HttpResponse<String> zip =
        http.send(
            HttpRequest.newBuilder(URI.create(link.get("url").asText())).GET().build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(zip.statusCode()).isEqualTo(200);
    assertThat(zip.body()).isEqualTo("zip");
    assertThat(zip.headers().firstValue("Content-Disposition").orElseThrow())
        .contains("Aula_1-frames.zip");

    String outro = Tokens.para(novoUsuario(), "outro@exemplo.com");
    assertThat(chamar(HttpMethod.GET, "/videos/" + id, outro, null).getStatusCode())
        .isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(chamar(HttpMethod.GET, "/videos", outro, null).getBody()).isEmpty();
  }

  @Test
  void falhaNoProcessamentoNotificaOUsuario() throws Exception {
    String usuario = novoUsuario();
    String token = Tokens.para(usuario, "joao@exemplo.com");
    String id = enviarVideo(token, new byte[100]);
    chamar(HttpMethod.POST, "/videos/" + id + "/upload-concluido", token, null);
    rabbit.receive("video.processar", 5000);

    publicarEvento(
        "video.processamento.falhou", Map.of("videoId", id, "motivo", "arquivo corrompido"));
    await().atMost(Duration.ofSeconds(10)).until(() -> status(token, id).equals("ERRO"));

    Message notificacao = rabbit.receive("video.notificacao", 5000);
    assertThat(notificacao).isNotNull();
    JsonNode envelope = json.readTree(notificacao.getBody());
    assertThat(envelope.get("tipo").asText()).isEqualTo("video.notificar.erro");
    assertThat(envelope.get("payload"))
        .isEqualTo(
            json.valueToTree(
                Map.of(
                    "videoId", id,
                    "usuarioId", usuario,
                    "email", "joao@exemplo.com",
                    "nomeArquivo", "Aula 1.mp4",
                    "motivo", "arquivo corrompido")));
    assertThat(
            chamar(HttpMethod.GET, "/videos/" + id, token, null)
                .getBody()
                .get("motivoErro")
                .asText())
        .isEqualTo("arquivo corrompido");
  }

  @Test
  void uploadAusenteOuGrandeDemaisNaoEntraNaFila() throws Exception {
    String token = Tokens.para(novoUsuario(), "a@exemplo.com");
    ResponseEntity<JsonNode> criado =
        chamar(
            HttpMethod.POST, "/videos", token, Map.of("nomeArquivo", "a.mp4", "tamanhoBytes", 10));
    String semArquivo = criado.getBody().get("id").asText();
    assertThat(
            chamar(HttpMethod.POST, "/videos/" + semArquivo + "/upload-concluido", token, null)
                .getStatusCode())
        .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY);

    assertThat(enviarComTamanhoDiferente(token, 1000, new byte[2 * 1024 * 1024])).isEqualTo(403);
    assertThat(enviarComTamanhoDiferente(token, 1000, new byte[10])).isEqualTo(403);

    assertThat(
            chamar(
                    HttpMethod.POST,
                    "/videos",
                    token,
                    Map.of("nomeArquivo", "a.exe", "tamanhoBytes", 10))
                .getStatusCode())
        .isEqualTo(HttpStatus.BAD_REQUEST);
  }

  @Test
  void mensagemInvalidaVaiParaADlq() {
    publicarBruto("{\"tipo\":".getBytes());
    publicarBruto(
        ("{\"messageId\":\"m1\",\"correlationId\":\"c\",\"tipo\":\"video.processamento.pausado\","
                + "\"ocorridoEm\":\"2026-12-01T13:00:00Z\",\"payload\":{\"videoId\":\""
                + UUID.randomUUID()
                + "\"}}")
            .getBytes());
    await()
        .atMost(Duration.ofSeconds(15))
        .until(() -> rabbit.execute(c -> c.messageCount("video.eventos.dlq")) >= 2);
  }

  @Test
  void tokenInvalidoEhRecusado() {
    String usuario = novoUsuario();
    assertThat(chamar(HttpMethod.GET, "/videos", null, null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(
            chamar(HttpMethod.GET, "/videos", Tokens.comAudiencia(usuario, "outra"), null)
                .getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(
            chamar(HttpMethod.GET, "/videos", Tokens.assinadoPorOutraChave(usuario), null)
                .getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(chamar(HttpMethod.GET, "/videos", Tokens.para(usuario, null), null).getStatusCode())
        .isEqualTo(HttpStatus.UNAUTHORIZED);
    assertThat(
            chamar(HttpMethod.GET, "/videos", Tokens.para(usuario, "a@exemplo.com"), null)
                .getStatusCode())
        .isEqualTo(HttpStatus.OK);
  }
}
