package br.com.videonet.video.adapter.web;

import br.com.videonet.video.domain.video.RegraDeNegocioException;
import br.com.videonet.video.usecase.mensageria.FalhaPublicacaoException;
import br.com.videonet.video.usecase.video.FalhaArmazenamentoException;
import br.com.videonet.video.usecase.video.UploadInvalidoException;
import br.com.videonet.video.usecase.video.VideoNaoConcluidoException;
import br.com.videonet.video.usecase.video.VideoNaoEncontradoException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/** Converte as exceções dos casos de uso em respostas RFC 7807 ({@link ProblemDetail}). */
@RestControllerAdvice
public class TratadorDeErros extends ResponseEntityExceptionHandler {

  private static final Logger LOG = LoggerFactory.getLogger(TratadorDeErros.class);

  @ExceptionHandler(RegraDeNegocioException.class)
  ProblemDetail dadosInvalidos(RegraDeNegocioException e) {
    return problema(HttpStatus.BAD_REQUEST, "Dados inválidos", e.getMessage());
  }

  @ExceptionHandler(VideoNaoEncontradoException.class)
  ProblemDetail naoEncontrado(VideoNaoEncontradoException e) {
    return problema(HttpStatus.NOT_FOUND, "Vídeo não encontrado", e.getMessage());
  }

  @ExceptionHandler(VideoNaoConcluidoException.class)
  ProblemDetail naoConcluido(VideoNaoConcluidoException e) {
    return problema(HttpStatus.CONFLICT, "Processamento não concluído", e.getMessage());
  }

  @ExceptionHandler(UploadInvalidoException.class)
  ProblemDetail uploadInvalido(UploadInvalidoException e) {
    return problema(HttpStatus.UNPROCESSABLE_ENTITY, "Upload inválido", e.getMessage());
  }

  @ExceptionHandler({FalhaPublicacaoException.class, FalhaArmazenamentoException.class})
  ProblemDetail indisponivel(RuntimeException e) {
    LOG.error("Dependência indisponível", e);
    return problema(
        HttpStatus.SERVICE_UNAVAILABLE,
        "Serviço indisponível",
        "não foi possível concluir agora; tente novamente em instantes");
  }

  private static ProblemDetail problema(HttpStatus status, String titulo, String detalhe) {
    ProblemDetail problema = ProblemDetail.forStatusAndDetail(status, detalhe);
    problema.setTitle(titulo);
    return problema;
  }
}
