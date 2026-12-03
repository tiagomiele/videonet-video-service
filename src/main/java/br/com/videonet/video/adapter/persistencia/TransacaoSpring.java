package br.com.videonet.video.adapter.persistencia;

import br.com.videonet.video.usecase.video.Transacao;
import java.util.function.Supplier;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class TransacaoSpring implements Transacao {

  private final TransactionTemplate template;

  public TransacaoSpring(TransactionTemplate template) {
    this.template = template;
  }

  @Override
  public <T> T executar(Supplier<T> bloco) {
    return template.execute(status -> bloco.get());
  }
}
