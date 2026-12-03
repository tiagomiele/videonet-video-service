package br.com.videonet.video.adapter.persistencia;

import br.com.videonet.video.usecase.mensageria.RegistroMensagensProcessadas;
import java.sql.Timestamp;
import java.time.Clock;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class RegistroMensagensProcessadasJdbc implements RegistroMensagensProcessadas {

  private final JdbcTemplate jdbc;
  private final Clock relogio;

  public RegistroMensagensProcessadasJdbc(JdbcTemplate jdbc, Clock relogio) {
    this.jdbc = jdbc;
    this.relogio = relogio;
  }

  /**
   * Com duas réplicas recebendo a mesma mensagem, o segundo insert espera o primeiro terminar: se
   * ele confirmou, nada é inserido; se desfez, a segunda réplica segue com o tratamento.
   */
  @Override
  @Transactional(propagation = Propagation.MANDATORY)
  public boolean registrarSeNova(String messageId) {
    return jdbc.update(
            "insert into mensagens_processadas (message_id, processada_em) values (?, ?)"
                + " on conflict (message_id) do nothing",
            messageId,
            Timestamp.from(relogio.instant()))
        == 1;
  }
}
