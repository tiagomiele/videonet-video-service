package br.com.videonet.video.usecase.video;

import br.com.videonet.video.domain.video.ArquivoVideo;
import br.com.videonet.video.domain.video.Dono;
import br.com.videonet.video.domain.video.StatusVideo;
import br.com.videonet.video.domain.video.Video;
import br.com.videonet.video.usecase.mensageria.Mensagem;
import br.com.videonet.video.usecase.mensageria.NotificacaoErroPayload;
import br.com.videonet.video.usecase.mensageria.ProcessarVideoPayload;
import br.com.videonet.video.usecase.mensageria.PublicadorMensagens;
import br.com.videonet.video.usecase.mensageria.RegistroMensagensProcessadas;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

/** Implementações em memória das portas, para os testes dos casos de uso. */
public final class Fakes {

  public static final Instant AGORA = Instant.parse("2026-12-01T13:00:00Z");
  public static final Dono MARIA = new Dono("u-maria", "maria@exemplo.com", "Maria");

  private Fakes() {}

  public static Video videoNovo(Dono dono) {
    return Video.novo(UUID.randomUUID(), dono, new ArquivoVideo("aula.mp4", 1000), AGORA);
  }

  /** Guarda cópias, como um banco: alterar o objeto em memória não altera o "banco". */
  public static class Repositorio implements VideoRepositorio {
    final Map<UUID, Video> videos = new HashMap<>();
    public boolean simularConcorrencia;

    @Override
    public void salvarNovo(Video video) {
      videos.put(video.id(), copia(video));
    }

    @Override
    public Optional<Video> buscarPorId(UUID id) {
      return Optional.ofNullable(videos.get(id)).map(Fakes::copia);
    }

    @Override
    public List<Video> listarDoUsuario(String usuarioId) {
      return videos.values().stream()
          .filter(v -> v.pertenceA(usuarioId))
          .sorted(Comparator.comparing(Video::criadoEm).reversed())
          .map(Fakes::copia)
          .toList();
    }

    @Override
    public boolean atualizar(Video video, StatusVideo statusAnterior) {
      Video atual = videos.get(video.id());
      if (simularConcorrencia || atual == null || atual.status() != statusAnterior) {
        return false;
      }
      videos.put(video.id(), copia(video));
      return true;
    }

    public Video noBanco(UUID id) {
      return videos.get(id);
    }
  }

  static Video copia(Video v) {
    return Video.reconstituir(
        v.id(),
        v.dono(),
        v.arquivo(),
        v.status(),
        v.processamento(),
        v.criadoEm(),
        v.atualizadoEm());
  }

  public static class Armazenamento implements ArmazenamentoVideos {
    public final Map<String, Long> objetos = new HashMap<>();
    public final List<String> removidos = new ArrayList<>();
    public String ultimoNomeDownload;

    @Override
    public UrlAssinada urlParaEnvio(String objetoVideo, long tamanhoBytes, Duration validade) {
      return new UrlAssinada("http://minio/put/" + objetoVideo, AGORA.plus(validade));
    }

    @Override
    public OptionalLong tamanhoDoVideo(String objetoVideo) {
      Long tamanho = objetos.get(objetoVideo);
      return tamanho == null ? OptionalLong.empty() : OptionalLong.of(tamanho);
    }

    @Override
    public void removerVideo(String objetoVideo) {
      objetos.remove(objetoVideo);
      removidos.add(objetoVideo);
    }

    @Override
    public UrlAssinada urlParaDownload(String objetoZip, String nomeDownload, Duration validade) {
      ultimoNomeDownload = nomeDownload;
      return new UrlAssinada("http://minio/get/" + objetoZip, AGORA.plus(validade));
    }
  }

  public static class Cache implements CacheVideos {
    public final Map<String, List<ResumoVideo>> valores = new HashMap<>();
    public final List<String> invalidados = new ArrayList<>();

    @Override
    public Optional<List<ResumoVideo>> buscar(String usuarioId) {
      return Optional.ofNullable(valores.get(usuarioId));
    }

    @Override
    public void guardar(String usuarioId, List<ResumoVideo> videos) {
      valores.put(usuarioId, videos);
    }

    @Override
    public void invalidar(String usuarioId) {
      valores.remove(usuarioId);
      invalidados.add(usuarioId);
    }
  }

  public static class Publicador implements PublicadorMensagens {
    public final List<Mensagem<ProcessarVideoPayload>> comandos = new ArrayList<>();
    public final List<Mensagem<NotificacaoErroPayload>> notificacoes = new ArrayList<>();
    public RuntimeException falha;

    @Override
    public void enviarComando(Mensagem<ProcessarVideoPayload> comando) {
      if (falha != null) {
        throw falha;
      }
      comandos.add(comando);
    }

    @Override
    public void enviarNotificacao(Mensagem<NotificacaoErroPayload> notificacao) {
      if (falha != null) {
        throw falha;
      }
      notificacoes.add(notificacao);
    }
  }

  public static class Registro implements RegistroMensagensProcessadas {
    public final Set<String> ids = new HashSet<>();

    @Override
    public boolean registrarSeNova(String messageId) {
      return ids.add(messageId);
    }
  }

  /** Executa direto; desfazer fica a cargo dos fakes (que gravam cópias). */
  public static class TransacaoDireta implements Transacao {
    public int execucoes;

    @Override
    public <T> T executar(Supplier<T> bloco) {
      execucoes++;
      return bloco.get();
    }
  }
}
