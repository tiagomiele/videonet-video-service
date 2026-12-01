package br.com.videonet.video.usecase.video;

import java.util.function.Supplier;

/** Executa um bloco numa transação do banco: tudo é gravado, ou nada. */
public interface Transacao {

  <T> T executar(Supplier<T> bloco);
}
