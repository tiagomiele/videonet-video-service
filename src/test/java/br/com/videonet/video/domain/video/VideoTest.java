package br.com.videonet.video.domain.video;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class VideoTest {

  private static final Instant AGORA = Instant.parse("2026-12-01T13:00:00Z");
  private static final Instant DEPOIS = AGORA.plusSeconds(60);
  private static final Dono DONO = new Dono("u-1", "maria@exemplo.com", "Maria");
  private static final PoliticaUpload POLITICA =
      new PoliticaUpload(Set.of("mp4", " MOV "), 10 * 1024 * 1024);

  private static Video novo() {
    return Video.novo(UUID.randomUUID(), DONO, new ArquivoVideo("aula.mp4", 100), AGORA);
  }

  @Test
  void fluxoCompletoAteConcluido() {
    Video video = novo();
    assertThat(video.status()).isEqualTo(StatusVideo.AGUARDANDO_UPLOAD);
    assertThat(video.objetoVideo()).isEqualTo("videos/u-1/" + video.id() + ".mp4");

    assertThat(video.colocarNaFila(150, DEPOIS)).isTrue();
    assertThat(video.arquivo().tamanhoBytes()).isEqualTo(150);
    assertThat(video.iniciarProcessamento(DEPOIS)).isTrue();
    assertThat(video.concluir("zips/x.zip", 12, DEPOIS)).isTrue();

    assertThat(video.status()).isEqualTo(StatusVideo.CONCLUIDO);
    assertThat(video.processamento().objetoZip()).isEqualTo("zips/x.zip");
    assertThat(video.processamento().quantidadeFrames()).isEqualTo(12);
    assertThat(video.atualizadoEm()).isEqualTo(DEPOIS);
    assertThat(video.criadoEm()).isEqualTo(AGORA);
  }

  @Test
  void eventoAtrasadoNaoVoltaOStatus() {
    Video video = novo();
    video.colocarNaFila(100, AGORA);
    video.concluir("zips/x.zip", 3, AGORA);

    assertThat(video.iniciarProcessamento(DEPOIS)).isFalse();
    assertThat(video.falhar("tarde", DEPOIS)).isFalse();
    assertThat(video.colocarNaFila(1, DEPOIS)).isFalse();
    assertThat(video.status()).isEqualTo(StatusVideo.CONCLUIDO);
    assertThat(video.atualizadoEm()).isEqualTo(AGORA);
  }

  @Test
  void falhaGuardaMotivoLimitado() {
    Video video = novo();
    assertThat(video.iniciarProcessamento(AGORA)).isFalse();
    video.colocarNaFila(100, AGORA);
    assertThat(video.falhar("x".repeat(600), DEPOIS)).isTrue();
    assertThat(video.processamento().motivoErro()).hasSize(Processamento.TAMANHO_MAXIMO_MOTIVO);

    Video outro = novo();
    outro.colocarNaFila(100, AGORA);
    outro.falhar("  ", DEPOIS);
    assertThat(outro.processamento().motivoErro()).isEqualTo("erro não informado");
  }

  @Test
  void concluidoExigeZipValido() {
    Video video = novo();
    video.colocarNaFila(100, AGORA);
    assertThatThrownBy(() -> video.concluir(" ", 1, AGORA))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> video.concluir("z.zip", -1, AGORA))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThat(video.status()).isEqualTo(StatusVideo.NA_FILA);
  }

  @Test
  void pertenceSoAoDono() {
    Video video = novo();
    assertThat(video.pertenceA("u-1")).isTrue();
    assertThat(video.pertenceA("u-2")).isFalse();
  }

  @ParameterizedTest
  @CsvSource({
    "AGUARDANDO_UPLOAD,NA_FILA,true",
    "AGUARDANDO_UPLOAD,PROCESSANDO,false",
    "NA_FILA,PROCESSANDO,true",
    "NA_FILA,CONCLUIDO,true",
    "NA_FILA,ERRO,true",
    "NA_FILA,AGUARDANDO_UPLOAD,false",
    "PROCESSANDO,CONCLUIDO,true",
    "PROCESSANDO,ERRO,true",
    "PROCESSANDO,NA_FILA,false",
    "CONCLUIDO,ERRO,false",
    "ERRO,CONCLUIDO,false"
  })
  void transicoes(StatusVideo origem, StatusVideo destino, boolean permitida) {
    assertThat(origem.podeIrPara(destino)).isEqualTo(permitida);
  }

  @Test
  void politicaValidaExtensaoTamanhoENome() {
    ArquivoVideo arquivo = POLITICA.validar("C:\\fakepath\\Aula Final.MOV", 500);
    assertThat(arquivo.nome()).isEqualTo("Aula Final.MOV");
    assertThat(arquivo.extensao()).isEqualTo("mov");
    assertThat(arquivo.nomeSemExtensao()).isEqualTo("Aula Final");
    assertThat(POLITICA.validar("pasta/a.mp4", 1).nome()).isEqualTo("a.mp4");

    assertThatThrownBy(() -> POLITICA.validar("a.exe", 1))
        .hasMessageContaining("formato não suportado")
        .hasMessageContaining("mov, mp4");
    assertThatThrownBy(() -> POLITICA.validar("semextensao", 1))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> POLITICA.validar("a.mp4", 11 * 1024 * 1024))
        .hasMessage("o arquivo passa do limite de 10 MB");
    assertThatThrownBy(() -> POLITICA.validar(null, 1)).hasMessage("nome do arquivo é obrigatório");
    assertThatThrownBy(() -> POLITICA.validar("a.mp4", 0)).hasMessage("o arquivo está vazio");
    assertThatThrownBy(() -> POLITICA.validar("x".repeat(256) + ".mp4", 1))
        .hasMessageContaining("até 255");
    assertThatThrownBy(() -> POLITICA.validar("a\u0000.mp4", 1))
        .hasMessageContaining("caracteres inválidos");
    assertThat(new ArquivoVideo(".mp4", 1).nomeSemExtensao()).isEqualTo(".mp4");
  }

  @Test
  void politicaExigeConfiguracaoValida() {
    assertThatThrownBy(() -> new PoliticaUpload(Set.of(), 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PoliticaUpload(null, 1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PoliticaUpload(Set.of("mp4"), 0))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void donoExigeIdEEmail() {
    assertThatThrownBy(() -> new Dono(" ", "a@b.c", null))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> new Dono(null, "a@b.c", null))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> new Dono("u", null, null)).isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> new Dono("u", "", null)).isInstanceOf(RegraDeNegocioException.class);
  }
}
