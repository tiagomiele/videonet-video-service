# ADR-002 - RabbitMQ com Saga orquestrada

**Status:** aceito

## Contexto
No projeto base, o processamento é síncrono: a requisição HTTP espera o ffmpeg terminar, e em um pico as requisições expiram e se perdem. O PDF exige:
- processar vários vídeos ao mesmo tempo;
- não perder requisições;
- notificar o usuário em caso de erro.

## Decisão
- O upload só registra o vídeo e publica o comando `video.processar` no RabbitMQ. A fila absorve o pico.
- O `videonet-video-service` é o orquestrador e o dono do status do vídeo, como o OS Service da Fase 4.
- O `videonet-processor-service` só processa e responde com eventos; ele não conhece e-mail nem usuário.
- O pedido de notificação vai pela fila `video.notificacao` para o `videonet-auth-service`, que envia o e-mail. Assim, o e-mail não se perde se o Auth estiver fora do ar.
- Todas as filas são duráveis, com `ack` manual, retry e DLQ. O envelope carrega `messageId` (idempotência) e `correlationId` (rastreio).
- A vazão é controlada pelo número de réplicas do processor × consumidores concorrentes por réplica.

## Consequências
- Nenhum pedido se perde: a mensagem fica na fila até um processor confirmar.
- Escala horizontal simples (réplicas no Compose, HPA no kind).
- Consistência eventual: o status muda de forma assíncrona e o usuário acompanha pela listagem.
- RabbitMQ local equivale ao SQS + DLQ em uma futura implantação na AWS (novo adaptador).
