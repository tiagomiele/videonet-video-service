package br.com.videonet.video.domain.video;

/** Resultado do processamento: ZIP e quantidade de frames no sucesso, ou o motivo da falha. */
public record Processamento(String objetoZip, Integer quantidadeFrames, String motivoErro) {

  public static final int TAMANHO_MAXIMO_MOTIVO = 500;

  public static Processamento pendente() {
    return new Processamento(null, null, null);
  }

  static Processamento concluido(String objetoZip, int quantidadeFrames) {
    if (objetoZip == null || objetoZip.isBlank()) {
      throw new RegraDeNegocioException("o objeto do ZIP é obrigatório");
    }
    if (quantidadeFrames < 0) {
      throw new RegraDeNegocioException("a quantidade de frames não pode ser negativa");
    }
    return new Processamento(objetoZip, quantidadeFrames, null);
  }

  static Processamento falhou(String motivo) {
    String texto = motivo == null || motivo.isBlank() ? "erro não informado" : motivo.strip();
    if (texto.length() > TAMANHO_MAXIMO_MOTIVO) {
      texto = texto.substring(0, TAMANHO_MAXIMO_MOTIVO);
    }
    return new Processamento(null, null, texto);
  }
}
