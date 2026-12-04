# Evidências da solução funcionando

Capturas da stack local (`subir-local.ps1` com 2 réplicas do Processor e as imagens publicadas no GHCR).

| # | Captura | O que mostra |
|---|---|---|
| 1 | [Página da demo](01-pagina-demo-lista-status.png) | Usuário logado, 2 vídeos `CONCLUIDO` com 5 frames e botão de download, e 1 arquivo corrompido em `ERRO` com o motivo |
| 2 | [E-mail de erro no Mailpit](02-mailpit-email-erro.png) | Aviso enviado ao dono do vídeo com o arquivo, o motivo e o identificador |
| 3 | [Filas no RabbitMQ](03-rabbitmq-filas-dlq.png) | As 3 filas e as 3 DLQs vazias depois do pico |
| 4 | [Alvos do Prometheus](04-prometheus-alvos.png) | Auth, Video, cada réplica do Processor e o RabbitMQ coletados |
| 5 | [Dashboard do Grafana](05-grafana-dashboard.png) | Serviços no ar, fila, DLQs, processamentos por minuto e por réplica, p50/p95, HTTP, JVM e CPU |
| 6 | [Relatório do Cucumber](06-cucumber-relatorio.png) | 9 de 9 cenários passando |
| 7 | [Swagger do Auth](07-swagger-auth.png) | Cadastro, confirmação, login e JWKS |
| 8 | [Swagger do Video](08-swagger-video.png) | Rotas de vídeos protegidas por JWT |

![Página da demo](01-pagina-demo-lista-status.png)
![E-mail de erro](02-mailpit-email-erro.png)
![Grafana](05-grafana-dashboard.png)
