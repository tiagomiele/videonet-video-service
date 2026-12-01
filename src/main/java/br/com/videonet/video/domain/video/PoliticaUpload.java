package br.com.videonet.video.domain.video;

import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;

/** Extensões aceitas e tamanho máximo de um vídeo. */
public record PoliticaUpload(Set<String> extensoes, long tamanhoMaximoBytes) {

  public PoliticaUpload {
    if (extensoes == null || extensoes.isEmpty()) {
      throw new IllegalArgumentException("informe ao menos uma extensão aceita");
    }
    if (tamanhoMaximoBytes <= 0) {
      throw new IllegalArgumentException("o tamanho máximo deve ser positivo");
    }
    TreeSet<String> normalizadas = new TreeSet<>();
    extensoes.forEach(e -> normalizadas.add(e.strip().toLowerCase(Locale.ROOT)));
    extensoes = Set.copyOf(normalizadas);
  }

  /** Valida o arquivo declarado pelo cliente; o nome perde qualquer caminho antes da validação. */
  public ArquivoVideo validar(String nomeInformado, long tamanhoBytes) {
    ArquivoVideo arquivo = new ArquivoVideo(semCaminho(nomeInformado), tamanhoBytes);
    if (!extensoes.contains(arquivo.extensao())) {
      throw new RegraDeNegocioException(
          "formato não suportado; envie um destes: " + String.join(", ", new TreeSet<>(extensoes)));
    }
    if (!cabe(tamanhoBytes)) {
      throw new RegraDeNegocioException(acimaDoLimite());
    }
    return arquivo;
  }

  public boolean cabe(long tamanhoBytes) {
    return tamanhoBytes <= tamanhoMaximoBytes;
  }

  public String acimaDoLimite() {
    return "o arquivo passa do limite de " + tamanhoMaximoBytes / (1024 * 1024) + " MB";
  }

  private static String semCaminho(String nome) {
    if (nome == null) {
      return null;
    }
    int barra = Math.max(nome.lastIndexOf('/'), nome.lastIndexOf('\\'));
    return nome.substring(barra + 1).strip();
  }
}
