# Escalabilidade e resiliência

## Vários vídeos ao mesmo tempo

- O trabalho pesado (ffmpeg) fica só no Processor, que é stateless e escala horizontalmente.
- **Vazão** = réplicas do Processor × consumidores por réplica (`PROCESSOR_CONCORRENCIA`, padrão `2-4`). Com 2 réplicas, até 8 vídeos são processados ao mesmo tempo.
- Cada consumidor usa `prefetch=1`: pega um vídeo por vez, e a fila distribui o trabalho entre as réplicas.
- **Compose:** `subir-local.ps1 -Processadores N`.
- **Kubernetes:** HPA de 2 a 6 réplicas por CPU ([`k8s/app`](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/k8s/app)).
- Auth e Video também são stateless (JWT, cache e contadores no Redis) e podem ter mais réplicas.

## Picos sem perder requisições

| Mecanismo | Efeito |
|---|---|
| Upload responde rápido | A API só grava o vídeo e publica o comando; não espera o ffmpeg |
| Upload direto ao MinIO | O tráfego dos arquivos não passa pela API |
| Fila durável + mensagens persistentes | O pico fica guardado no RabbitMQ, mesmo com restart |
| Publisher confirms | O Video só responde 202 depois que o RabbitMQ confirmou o comando |
| `ack` manual no fim | Se uma réplica cair no meio, a mensagem volta para a fila e outra réplica processa |
| Retry com espera crescente | Falhas temporárias (MinIO, banco, RabbitMQ) são tentadas 3 vezes |
| DLQ por fila | O que não deu para processar fica guardado para análise e reprocessamento |
| Idempotência por `messageId` | Reentregas não reprocessam nem duplicam e-mails |

## Evidência do pico

O teste k6 ([`pico-uploads.js`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/k6/pico-uploads.js)) dispara uploads simultâneos de vídeos reais e só passa se todos os vídeos chegarem a `CONCLUIDO`, as 3 DLQs estiverem vazias, as falhas HTTP ficarem abaixo de 1% e o p95 da API abaixo de 1 s.

| Execução | Usuários virtuais | Uploads | Concluídos | DLQs | Falhas HTTP |
|---|---:|---:|---:|---:|---:|
| Local, 2 réplicas | 30 | 60 | 60 | 0 | 0% |
| Local, 2 réplicas | 10 | 30 | 30 | 0 | 0% (p95 da API 311 ms) |
| CI ([job E2E](https://github.com/tiagomiele/videonet-kubernetes-infra/actions/runs/47328345777)) | 10 | 20 | 20 | 0 | 0% |

## Observando a escala

O dashboard do Grafana mostra a fila `video.processar` subindo e descendo durante o pico, os processamentos por réplica, as DLQs e a duração p50/p95 ([captura](../evidencias/05-grafana-dashboard.png)).
