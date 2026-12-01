package br.com.videonet.video.domain.video;

import java.util.Locale;

/** Nome (sem caminho) e tamanho do arquivo enviado. */
public record ArquivoVideo(String nome, long tamanhoBytes) {

  public static final int TAMANHO_MAXIMO_NOME = 255;

  public ArquivoVideo {
    if (nome == null || nome.isBlank()) {
      throw new RegraDeNegocioException("nome do arquivo é obrigatório");
    }
    if (nome.length() > TAMANHO_MAXIMO_NOME) {
      throw new RegraDeNegocioException(
          "nome do arquivo deve ter até " + TAMANHO_MAXIMO_NOME + " caracteres");
    }
    if (nome.chars().anyMatch(c -> Character.isISOControl(c) || c == '/' || c == '\\')) {
      throw new RegraDeNegocioException("nome do arquivo contém caracteres inválidos");
    }
    if (tamanhoBytes <= 0) {
      throw new RegraDeNegocioException("o arquivo está vazio");
    }
  }

  /** Extensão em minúsculas, sem o ponto; vazia se o nome não tiver extensão. */
  public String extensao() {
    int ponto = nome.lastIndexOf('.');
    return ponto < 0 ? "" : nome.substring(ponto + 1).toLowerCase(Locale.ROOT);
  }

  /** Nome sem a extensão, usado no nome do ZIP para download. */
  public String nomeSemExtensao() {
    int ponto = nome.lastIndexOf('.');
    return ponto <= 0 ? nome : nome.substring(0, ponto);
  }

  public ArquivoVideo comTamanho(long novoTamanho) {
    return new ArquivoVideo(nome, novoTamanho);
  }
}
