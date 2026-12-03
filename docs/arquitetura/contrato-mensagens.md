# Contrato de mensagens - VideoNet

Todas as mensagens trafegam no RabbitMQ em JSON (UTF-8) dentro do mesmo envelope, implementado em `usecase.mensageria.Mensagem<T>` nos três serviços.

## Envelope

| Campo | Tipo | Regra |
|---|---|---|
| `messageId` | UUID (texto) | Único por mensagem. O consumidor usa este campo para idempotência: uma mensagem já processada é descartada. |
| `correlationId` | texto | Igual em todas as mensagens do mesmo vídeo (Saga). Gravado no MDC dos logs e propagado no cabeçalho HTTP `X-Correlation-Id`. |
| `tipo` | texto | Nome do comando ou evento (tabela abaixo). |
| `ocorridoEm` | ISO-8601 UTC | Momento em que a mensagem foi criada. |
| `payload` | objeto | Conteúdo específico de cada tipo. |

```json
{
  "messageId": "6f1c2b0e-8d3a-4e7b-9a55-0c2f7d1e9b10",
  "correlationId": "b3e1f0a2-5c4d-4f6e-8a9b-1c2d3e4f5a6b",
  "tipo": "video.processar",
  "ocorridoEm": "2026-12-01T13:00:00Z",
  "payload": { "videoId": "b3e1f0a2-...", "usuarioId": "42", "objetoVideo": "videos/42/b3e1f0a2.mp4" }
}
```

## Exchanges e filas

| Exchange (direct) | Fila | Produtor | Consumidor | Retry / DLQ |
|---|---|---|---|---|
| `videonet.comandos` | `video.processar` | Video Service | Processor Service | 3 tentativas com espera crescente; depois `video.processar.dlq` |
| `videonet.eventos` | `video.eventos` | Processor Service | Video Service | 3 tentativas; depois `video.eventos.dlq` |
| `videonet.notificacoes` | `video.notificacao` | Video Service | Auth Service | 3 tentativas; depois `video.notificacao.dlq` |

As filas são `durable`, as mensagens são persistentes e o consumidor confirma (`ack`) só depois de concluir o trabalho. Assim, nenhuma mensagem se perde em pico ou queda de serviço.

## Tipos

| `tipo` | Fila | Payload |
|---|---|---|
| `video.processar` | `video.processar` | `videoId`, `usuarioId`, `objetoVideo` |
| `video.processamento.iniciado` | `video.eventos` | `videoId` |
| `video.processamento.concluido` | `video.eventos` | `videoId`, `objetoZip`, `quantidadeFrames` |
| `video.processamento.falhou` | `video.eventos` | `videoId`, `motivo` |
| `video.notificar.erro` | `video.notificacao` | `videoId`, `usuarioId`, `email`, `nomeArquivo`, `motivo` |

## Saga (orquestrada pelo Video Service)

1. `POST /videos` cria o vídeo em `AGUARDANDO_UPLOAD` e devolve a URL pré-assinada do MinIO.
2. A confirmação do upload muda o status para `NA_FILA` e publica `video.processar`.
3. O Processor publica `video.processamento.iniciado`, e o Video Service muda para `PROCESSANDO`.
4. Em caso de sucesso, `video.processamento.concluido` leva o status para `CONCLUIDO`.
5. Em caso de erro (ou retries esgotados), `video.processamento.falhou` leva o status para `ERRO`, e o Video Service publica `video.notificar.erro`.
6. O Auth Service envia o e-mail (Mailpit no ambiente local).

Transições válidas: `AGUARDANDO_UPLOAD → NA_FILA → PROCESSANDO → CONCLUIDO | ERRO`. Um evento fora de ordem ou repetido é ignorado (idempotência por `messageId` e pelo status atual). De `NA_FILA` o vídeo também aceita `CONCLUIDO` ou `ERRO` direto, porque o evento de início pode chegar depois do resultado (ou se perder) e o resultado não pode ser descartado.
