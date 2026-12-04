# Visão geral da arquitetura

A VideoNet é formada por 3 microsserviços Spring Boot e 2 repositórios de infraestrutura. Toda a comunicação entre os serviços passa pelo RabbitMQ; o REST síncrono fica entre o navegador e as APIs (e na leitura da JWKS do Auth pelo Video).

## Componentes

| Componente | Responsabilidade | Entradas | Saídas | Dados |
|---|---|---|---|---|
| **Auth Service** | Cadastro com confirmação de e-mail, login, emissão de JWT RS256, JWKS, limite de tentativas, e-mail de erro | `POST /auth/cadastro`, `GET /auth/confirmacao`, `POST /auth/login`, fila `video.notificacao` | JWT, e-mails (SMTP) | Schema `auth` (`usuarios`, `confirmacoes_email`, `mensagens_processadas`), Redis (contadores de tentativas) |
| **Video Service** | API de vídeos, URLs pré-assinadas, status por usuário, Saga, página da demo | `/videos/**` com JWT, fila `video.eventos` | Comando `video.processar`, pedido `video.notificar.erro` | Schema `video` (`videos`, `mensagens_processadas`), Redis (cache da lista), bucket `videonet-videos` |
| **Processor Service** | Baixar o vídeo, extrair 1 frame/s com ffmpeg, gerar e enviar o ZIP | Fila `video.processar` | Eventos `iniciado`, `concluido`, `falhou` | Schema `processor` (`mensagens_processadas`), bucket `videonet-zips` |
| **Database Infra** | PostgreSQL, Redis, RabbitMQ, MinIO e Mailpit locais, com criação de schemas, usuários, filas, DLQs e buckets | — | — | `sql/01-schemas.sql`, `rabbitmq/definitions.json`, `minio-init` |
| **Kubernetes Infra** | Stack completa (Compose), observabilidade, manifests Kubernetes com HPA, testes de ponta a ponta | — | — | — |

## Decisões principais

- **Upload direto ao MinIO:** o vídeo (até 500 MB) não passa pela API. A URL pré-assinada aceita só o tamanho declarado, e a confirmação confere o objeto antes de enfileirar.
- **Banco por serviço:** um schema e um usuário PostgreSQL por serviço, sem acesso aos outros schemas. As tabelas são criadas pelo Flyway de cada serviço.
- **Orquestração, não coreografia:** o Video Service é o único dono do status ([ADR-002](../adr/ADR-002-mensageria-saga-orquestrada.md)).
- **Dados de contato no vídeo:** o vídeo guarda o e-mail e o nome do JWT. Assim, o aviso de erro não precisa consultar o Auth de forma síncrona.
- **Mesmo envelope de mensagem** nos 3 serviços (`messageId`, `correlationId`, `tipo`, `ocorridoEm`, `payload`), descrito no [contrato das mensagens](contrato-mensagens.md).

## Implantação local

```mermaid
flowchart TB
    subgraph Host[Máquina local - Docker]
        subgraph Rede[rede Docker videonet]
            auth[auth :8081]
            video[video :8082]
            proc1[processor-1]
            proc2[processor-N]
            pg[(postgres)]
            redis[(redis)]
            mq{{rabbitmq}}
            minio[(minio :9000)]
            mail[mailpit :8025]
            prom[prometheus :9090]
            graf[grafana :3000]
        end
    end
    browser([Navegador]) --> video
    browser --> auth
    browser --> minio
```

Todas as portas ficam presas a `127.0.0.1`. O Processor não expõe porta e escala com `--scale processor=N` (Compose) ou pelo HPA (kind).
