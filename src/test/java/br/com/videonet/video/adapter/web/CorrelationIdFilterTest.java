package br.com.videonet.video.adapter.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class CorrelationIdFilterTest {

  private final CorrelationIdFilter filtro = new CorrelationIdFilter();

  @Test
  void mantemCorrelationIdValido() {
    assertThat(CorrelationIdFilter.resolver("abc-123_X.9")).isEqualTo("abc-123_X.9");
  }

  @Test
  void geraNovoQuandoAusente() {
    assertThat(CorrelationIdFilter.resolver(null)).hasSize(36);
  }

  @Test
  void geraNovoQuandoFormatoInvalido() {
    assertThat(CorrelationIdFilter.resolver("linha\nquebrada")).hasSize(36);
    assertThat(CorrelationIdFilter.resolver("")).hasSize(36);
    assertThat(CorrelationIdFilter.resolver("a".repeat(101))).hasSize(36);
  }

  @Test
  void colocaNoMdcDuranteARequisicaoELimpaDepois() throws Exception {
    MockHttpServletRequest request = new MockHttpServletRequest();
    request.addHeader(CorrelationIdFilter.HEADER, "req-1");
    MockHttpServletResponse response = new MockHttpServletResponse();
    AtomicReference<String> duranteRequisicao = new AtomicReference<>();

    filtro.doFilter(
        request,
        response,
        (req, res) -> duranteRequisicao.set(MDC.get(CorrelationIdFilter.MDC_KEY)));

    assertThat(duranteRequisicao.get()).isEqualTo("req-1");
    assertThat(response.getHeader(CorrelationIdFilter.HEADER)).isEqualTo("req-1");
    assertThat(MDC.get(CorrelationIdFilter.MDC_KEY)).isNull();
  }
}
