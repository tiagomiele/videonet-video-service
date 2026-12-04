# Roteiro do vídeo de apresentação (até 10 minutos)

O enunciado pede: documentação, arquitetura escolhida e o projeto funcionando. O roteiro soma 9 min 30 s, deixando folga.

## Antes de gravar

```powershell
cd videonet-kubernetes-infra
.\scripts\derrubar-local.ps1 -Limpar      # começa do zero
.\scripts\subir-local.ps1 -Processadores 3
.\scripts\verificar-local.ps1
```

- Deixe abertas as abas: GitHub (README central), página da demo (http://localhost:8082/), Mailpit (http://localhost:8025), RabbitMQ (http://localhost:15672) e Grafana (http://localhost:3000).
- Separe um vídeo curto (`.mp4`) e um arquivo corrompido (um `.txt` renomeado para `.mp4`).

## Roteiro

| Tempo | Parte | O que mostrar | O que dizer |
|---|---|---|---|
| 0:00–0:45 | Abertura | README central no GitHub | O problema da FIAP X; o projeto base em Go era síncrono, sem login, sem fila e sem testes |
| 0:45–2:00 | Documentação | Índice do README, tabela dos 5 repositórios, `README-requisitos-obrigatorios-fase5.md` | Cada requisito do enunciado tem a implementação e a evidência ligadas |
| 2:00–4:00 | Arquitetura | Diagrama de arquitetura e da Saga no README; ADRs | Upload direto ao MinIO; RabbitMQ absorve o pico; o Video orquestra a Saga; o Processor escala; o Auth envia o e-mail; Clean Architecture com 4 anéis validados pelo ArchUnit |
| 4:00–6:30 | Funcionando | Página da demo: cadastro → link no Mailpit → login → upload do vídeo e do arquivo corrompido → lista mudando para `CONCLUIDO` e `ERRO` → baixar o ZIP e abrir os PNGs → e-mail de erro no Mailpit | Requisitos de usuário e senha, listagem de status e notificação de erro |
| 6:30–8:15 | Pico e escala | Rodar `.\scripts\testar-carga.ps1 -Usuarios 30 -Uploads 60`; mostrar a fila `video.processar` subindo no RabbitMQ e o Grafana (processamentos por réplica, p50/p95, DLQs em 0) | Vários vídeos ao mesmo tempo, nenhum pedido perdido; mais vazão com `-Processadores N` ou HPA |
| 8:15–9:15 | Qualidade e CI/CD | Aba Actions de um serviço e do `videonet-kubernetes-infra` (job de ponta a ponta), relatório do Cucumber, SonarCloud | Testes unitários, Testcontainers, Cucumber, Newman e k6; cobertura mínima de 80%; imagens publicadas no GHCR |
| 9:15–9:30 | Encerramento | Seção 12 do README | Tudo roda localmente; a evolução para a AWS troca configuração e adaptadores, sem mexer no domínio |

## Dicas

- O teste de carga leva cerca de 1 a 2 minutos; comece-o e fale sobre a escala enquanto ele roda.
- Se o tempo apertar, reduza para `-Usuarios 10 -Uploads 20`.
- O painel p50/p95 precisa de processamentos nos últimos 5 minutos: abra o Grafana depois de iniciar o pico.
