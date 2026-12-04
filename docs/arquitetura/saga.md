# Saga orquestrada

O processamento de um vídeo envolve 3 serviços e não cabe em uma transação única. A VideoNet usa uma **Saga orquestrada**: o Video Service guarda o estado, envia os comandos e reage aos eventos ([ADR-002](../adr/ADR-002-mensageria-saga-orquestrada.md)).

## Passos

| # | Quem | O que faz | Status |
|---|---|---|---|
| 1 | Video | `POST /videos` valida extensão e tamanho e devolve a URL pré-assinada | `AGUARDANDO_UPLOAD` |
| 2 | Navegador | Envia o arquivo direto ao MinIO | — |
| 3 | Video | `POST /videos/{id}/upload-concluido` confere o objeto e publica `video.processar` na mesma transação da mudança de status | `NA_FILA` |
| 4 | Processor | Publica `video.processamento.iniciado` | `PROCESSANDO` |
| 5 | Processor | Baixa, extrai os frames, gera e envia o ZIP, publica `video.processamento.concluido` | `CONCLUIDO` |
| 5' | Processor | Em falha definitiva ou depois de 3 tentativas, publica `video.processamento.falhou` com o motivo | `ERRO` |
| 6' | Video | Publica `video.notificar.erro` com e-mail, nome, arquivo e motivo | — |
| 7' | Auth | Envia o e-mail de erro | — |

## Compensação e falhas

| Situação | Tratamento |
|---|---|
| Arquivo corrompido, sem frames, ffmpeg excedeu o tempo, objeto ausente | Falha definitiva: `falhou` sem retry → `ERRO` + e-mail |
| MinIO, banco ou RabbitMQ indisponíveis no Processor | 3 tentativas com espera crescente; depois `falhou` e o comando vai para `video.processar.dlq` |
| Evento chega antes da confirmação ser gravada | O Video tenta de novo (retry do listener) |
| Evento repetido | Ignorado pelo `messageId` (tabela `mensagens_processadas`) |
| Evento fora de ordem | Ignorado pela máquina de status; `concluido`/`falhou` são aceitos direto de `NA_FILA` |
| Mensagem inválida (JSON quebrado) | Vai direto para a DLQ |
| Auth fora do ar | O pedido de e-mail fica na fila `video.notificacao` até o Auth voltar |

Não há rollback de upload: um vídeo em `ERRO` pode ser reenviado pelo usuário. O ZIP só é gravado no MinIO antes do evento `concluido`, então um `CONCLUIDO` sempre tem o arquivo.

## Implementação

| Peça | Arquivo |
|---|---|
| Máquina de status | [`StatusVideo`](../../src/main/java/br/com/videonet/video/domain/video/StatusVideo.java) e [`Video`](../../src/main/java/br/com/videonet/video/domain/video/Video.java) |
| Confirmação e comando | [`ConfirmarUpload`](../../src/main/java/br/com/videonet/video/usecase/video/ConfirmarUpload.java) |
| Reação aos eventos | [`TratarEventoProcessamento`](../../src/main/java/br/com/videonet/video/usecase/saga/TratarEventoProcessamento.java) e [`EventosProcessamentoListener`](../../src/main/java/br/com/videonet/video/adapter/mensageria/EventosProcessamentoListener.java) |
| Processamento | [`ProcessarVideo`](https://github.com/tiagomiele/videonet-processor-service/blob/main/src/main/java/br/com/videonet/processor/usecase/processamento/ProcessarVideo.java) e [`ComandosProcessamentoListener`](https://github.com/tiagomiele/videonet-processor-service/blob/main/src/main/java/br/com/videonet/processor/adapter/mensageria/ComandosProcessamentoListener.java) |
| E-mail de erro | [`NotificarErroProcessamento`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/usecase/notificacao/NotificarErroProcessamento.java) e [`NotificacaoErroListener`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/adapter/mensageria/NotificacaoErroListener.java) |

O diagrama de sequência e a máquina de status estão no [README central](../../README.md#5-saga-orquestrada).
