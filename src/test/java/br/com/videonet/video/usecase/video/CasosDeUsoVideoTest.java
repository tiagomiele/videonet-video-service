package br.com.videonet.video.usecase.video;

import static br.com.videonet.video.usecase.video.Fakes.AGORA;
import static br.com.videonet.video.usecase.video.Fakes.MARIA;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import br.com.videonet.video.domain.video.Dono;
import br.com.videonet.video.domain.video.PoliticaUpload;
import br.com.videonet.video.domain.video.RegraDeNegocioException;
import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.FalhaPublicacaoException;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.ProcessarVideoPayload;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class CasosDeUsoVideoTest {

  private final Fakes.Repositorio repositorio = new Fakes.Repositorio();
  private final Fakes.Armazenamento armazenamento = new Fakes.Armazenamento();
  private final Fakes.Cache cache = new Fakes.Cache();
  private final Fakes.Publicador publicador = new Fakes.Publicador();
  private final Fakes.TransacaoDireta transacao = new Fakes.TransacaoDireta();
  private final Clock relogio = Clock.fixed(AGORA, ZoneOffset.UTC);
  private final PoliticaUpload politica = new PoliticaUpload(Set.of("mp4"), 5000);

  private final SolicitarUpload solicitar =
      new SolicitarUpload(
          repositorio, armazenamento, cache, politica, Duration.ofMinutes(15), relogio);
  private final ConfirmarUpload confirmar =
      new ConfirmarUpload(
          repositorio, armazenamento, publicador, cache, transacao, politica, relogio);
  private final ListarVideos listar = new ListarVideos(repositorio, cache);
  private final GerarLinkDownload download =
      new GerarLinkDownload(repositorio, armazenamento, Duration.ofMinutes(5));

  private Video solicitarAula() {
    return solicitar.executar(MARIA, "aula.mp4", 1000).video();
  }

  @Test
  void solicitarRegistraOVideoEDevolveUrlDeEnvio() {
    SolicitarUpload.UploadAutorizado autorizado = solicitar.executar(MARIA, "aula.mp4", 1000);

    Video video = autorizado.video();
    assertThat(video.status()).isEqualTo(StatusVideo.AGUARDANDO_UPLOAD);
    assertThat(repositorio.noBanco(video.id())).isNotNull();
    assertThat(autorizado.url().url()).endsWith(video.objetoVideo());
    assertThat(autorizado.url().expiraEm()).isEqualTo(AGORA.plusSeconds(900));
    assertThat(cache.invalidados).containsExactly(MARIA.usuarioId());
  }

  @Test
  void solicitarRecusaArquivoInvalidoSemGravar() {
    assertThatThrownBy(() -> solicitar.executar(MARIA, "aula.avi", 10))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThatThrownBy(() -> solicitar.executar(MARIA, "aula.mp4", 6000))
        .isInstanceOf(RegraDeNegocioException.class);
    assertThat(repositorio.videos).isEmpty();
  }

  @Test
  void confirmarColocaNaFilaEPublicaOComandoUmaVez() {
    Video video = solicitarAula();
    armazenamento.objetos.put(video.objetoVideo(), 1200L);

    Video naFila = confirmar.executar(video.id(), MARIA.usuarioId());

    assertThat(naFila.status()).isEqualTo(StatusVideo.NA_FILA);
    assertThat(repositorio.noBanco(video.id()).arquivo().tamanhoBytes()).isEqualTo(1200);
    Mensagem<ProcessarVideoPayload> comando = publicador.comandos.get(0);
    assertThat(comando.tipo()).isEqualTo(ProcessarVideoPayload.TIPO);
    assertThat(comando.correlationId()).isEqualTo(video.id().toString());
    assertThat(comando.payload())
        .isEqualTo(
            new ProcessarVideoPayload(
                video.id().toString(), MARIA.usuarioId(), video.objetoVideo()));

    assertThat(confirmar.executar(video.id(), MARIA.usuarioId()).status())
        .isEqualTo(StatusVideo.NA_FILA);
    assertThat(publicador.comandos).hasSize(1);
  }

  @Test
  void confirmacaoConcorrentePerdedoraNaoPublica() {
    Video video = solicitarAula();
    armazenamento.objetos.put(video.objetoVideo(), 1000L);
    repositorio.simularConcorrencia = true;

    Video resultado = confirmar.executar(video.id(), MARIA.usuarioId());

    assertThat(resultado.status()).isEqualTo(StatusVideo.AGUARDANDO_UPLOAD);
    assertThat(publicador.comandos).isEmpty();
  }

  @Test
  void confirmarSemArquivoVazioOuGrandeDemais() {
    Video video = solicitarAula();
    assertThatThrownBy(() -> confirmar.executar(video.id(), MARIA.usuarioId()))
        .isInstanceOf(UploadInvalidoException.class)
        .hasMessageContaining("ainda não chegou");

    armazenamento.objetos.put(video.objetoVideo(), 0L);
    assertThatThrownBy(() -> confirmar.executar(video.id(), MARIA.usuarioId()))
        .hasMessageContaining("vazio");

    armazenamento.objetos.put(video.objetoVideo(), 9000L);
    assertThatThrownBy(() -> confirmar.executar(video.id(), MARIA.usuarioId()))
        .hasMessageContaining("limite");
    assertThat(armazenamento.removidos).containsExactly(video.objetoVideo());
    assertThat(repositorio.noBanco(video.id()).status()).isEqualTo(StatusVideo.AGUARDANDO_UPLOAD);
  }

  @Test
  void falhaNaPublicacaoPropagaParaDesfazerATransacao() {
    Video video = solicitarAula();
    armazenamento.objetos.put(video.objetoVideo(), 1000L);
    publicador.falha = new FalhaPublicacaoException("fora", null);

    assertThatThrownBy(() -> confirmar.executar(video.id(), MARIA.usuarioId()))
        .isInstanceOf(FalhaPublicacaoException.class);
    assertThat(transacao.execucoes).isEqualTo(1);
  }

  @Test
  void videoDeOutroUsuarioNaoEhEncontrado() {
    Video video = solicitarAula();
    String outro = "u-joao";
    UUID inexistente = UUID.randomUUID();

    assertThatThrownBy(() -> confirmar.executar(video.id(), outro))
        .isInstanceOf(VideoNaoEncontradoException.class);
    assertThatThrownBy(() -> listar.detalhar(video.id(), outro))
        .isInstanceOf(VideoNaoEncontradoException.class);
    assertThatThrownBy(() -> download.executar(video.id(), outro))
        .isInstanceOf(VideoNaoEncontradoException.class);
    assertThatThrownBy(() -> listar.detalhar(inexistente, MARIA.usuarioId()))
        .isInstanceOf(VideoNaoEncontradoException.class);
  }

  @Test
  void listarUsaOCacheDepoisDaPrimeiraConsulta() {
    Video video = solicitarAula();
    solicitar.executar(new Dono("u-joao", "joao@exemplo.com", null), "outro.mp4", 10);

    List<ResumoVideo> primeira = listar.doUsuario(MARIA.usuarioId());
    assertThat(primeira).extracting(ResumoVideo::id).containsExactly(video.id());
    assertThat(cache.valores).containsKey(MARIA.usuarioId());

    repositorio.videos.clear();
    assertThat(listar.doUsuario(MARIA.usuarioId())).isEqualTo(primeira);
  }

  @Test
  void downloadSoParaVideoConcluido() {
    Video video = solicitarAula();
    assertThatThrownBy(() -> download.executar(video.id(), MARIA.usuarioId()))
        .isInstanceOf(VideoNaoConcluidoException.class)
        .hasMessageContaining("AGUARDANDO_UPLOAD");

    Video atual = repositorio.noBanco(video.id());
    atual.colocarNaFila(1000, AGORA);
    atual.concluir("zips/u-maria/" + video.id() + ".zip", 10, AGORA);

    UrlAssinada url = download.executar(video.id(), MARIA.usuarioId());
    assertThat(url.url()).endsWith(video.id() + ".zip");
    assertThat(url.expiraEm()).isEqualTo(AGORA.plusSeconds(300));
    assertThat(armazenamento.ultimoNomeDownload).isEqualTo("aula-frames.zip");
  }
}
