package br.com.videonet.video.adapter.armazenamento;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ArmazenamentoS3Test {

  @Test
  void nomeDoDownloadSemCaracteresQueQuebramOHeader() {
    assertThat(ArmazenamentoS3.contentDisposition("Aula \"1\"; ç.zip"))
        .isEqualTo(
            "attachment; filename=\"Aula__1____.zip\";"
                + " filename*=UTF-8''Aula%20%221%22%3B%20%C3%A7.zip");
  }
}
