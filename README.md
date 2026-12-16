# VideoNet — documentação central (Hackathon Fase 5 - SOAT/FIAP)

Solução **VideoNet** para a FIAP X: o usuário entra com e-mail e senha, envia vídeos, acompanha o status e baixa um `.zip` com os frames de cada vídeo. Este repositório (`videonet-video-service`) é o orquestrador da solução e guarda a documentação central, como o OS Service na Fase 4.

- **Requisitos e evidências:** [README-requisitos-obrigatorios-fase5.md](README-requisitos-obrigatorios-fase5.md)
- **Roteiro do vídeo de apresentação:** [docs/roteiro-video.md](docs/roteiro-video.md)
- **Capturas da solução funcionando:** [docs/evidencias](docs/evidencias/README.md)

## Índice

1. [Visão de negócio](#1-visão-de-negócio)
2. [Evolução do projeto base](#2-evolução-do-projeto-base)
3. [Repositórios da solução](#3-repositórios-da-solução)
4. [Arquitetura](#4-arquitetura)
5. [Saga orquestrada](#5-saga-orquestrada)
6. [Clean Architecture e SOLID](#6-clean-architecture-e-solid)
7. [Tecnologias](#7-tecnologias)
8. [Executar a solução completa](#8-executar-a-solução-completa)
9. [Testes e qualidade](#9-testes-e-qualidade)
10. [CI/CD](#10-cicd)
11. [Observabilidade](#11-observabilidade)
12. [Evolução futura para a AWS](#12-evolução-futura-para-a-aws)
13. [Video Service (este repositório)](#13-video-service-este-repositório)
14. [Documentação e decisões](#14-documentação-e-decisões)

## 1. Visão de negócio

A FIAP X apresentou aos investidores um protótipo que recebe um vídeo e devolve as imagens dele em um `.zip`. Os investidores querem uma versão em que vários usuários possam enviar vídeos e baixar o resultado, com segurança, sem perder pedidos nos picos e com aviso quando algo der errado.

| Necessidade | Como a VideoNet atende |
|---|---|
| Enviar vídeos e baixar o ZIP | Página web, upload direto ao armazenamento de objetos e link temporário de download |
| Vários vídeos ao mesmo tempo | Fila RabbitMQ consumida por N réplicas do Processor, cada uma com vários consumidores |
| Não perder pedidos em pico | Fila durável, mensagens persistentes, `ack` só no fim, retry e DLQ |
| Acesso protegido | Cadastro com confirmação de e-mail, login com BCrypt e JWT RS256 |
| Acompanhar os vídeos | Listagem de status por usuário, com cache Redis |
| Saber quando deu erro | E-mail enviado pelo Auth Service a partir da fila `video.notificacao` |

## 2. Evolução do projeto base

| Projeto base (Go) | VideoNet (Java 21 / Spring Boot) |
|---|---|
| Um único `main.go` com HTTP, ffmpeg, ZIP e disco | 3 microsserviços com Clean Architecture e 2 repositórios de infraestrutura |
| Processamento síncrono: a requisição espera o ffmpeg | Upload registra o pedido e publica um comando; o Processor trabalha de forma assíncrona |
| Sem login | Cadastro, confirmação de e-mail, login, JWT RS256 validado por JWKS e limite de tentativas |
| Arquivos no disco local | MinIO (S3) com URLs pré-assinadas, PostgreSQL para o status e Redis para cache |
| Sem aviso de erro | Saga com evento de falha e e-mail ao usuário |
| Sem testes, sem CI | Testes unitários, de arquitetura, de integração (Testcontainers), BDD, contrato e carga; CI/CD no GitHub Actions |
| Sem métricas | Prometheus + Grafana com p50/p95 do processamento, filas e DLQs |

## 3. Repositórios da solução

| Repositório | Papel | Persistência |
|---|---|---|
| [videonet-auth-service](https://github.com/tiagomiele/videonet-auth-service) | Cadastro com confirmação de e-mail, login (BCrypt, JWT RS256/JWKS), limite de tentativas e e-mail de erro | PostgreSQL (schema `auth`), Redis (tentativas) |
| [videonet-video-service](https://github.com/tiagomiele/videonet-video-service) | **Este repositório:** API de vídeos, upload/download pré-assinado, status por usuário, Saga, página da demo e documentação central | PostgreSQL (schema `video`), Redis (cache), MinIO |
| [videonet-processor-service](https://github.com/tiagomiele/videonet-processor-service) | Worker: ffmpeg (1 frame/s), ZIP, idempotência, retry e DLQ | PostgreSQL (schema `processor`), MinIO |
| [videonet-database-infra](https://github.com/tiagomiele/videonet-database-infra) | PostgreSQL, Redis, RabbitMQ (filas + DLQs), MinIO e Mailpit locais, com os scripts de criação | — |
| [videonet-kubernetes-infra](https://github.com/tiagomiele/videonet-kubernetes-infra) | Stack completa em Docker Compose, Prometheus/Grafana, Kubernetes (kind + HPA) e testes de ponta a ponta (Cucumber, Newman, k6) | — |

## 4. Arquitetura

```mermaid
flowchart LR
    U([Usuário no navegador])
    subgraph App[Aplicação]
        P[Página da demo<br/>/index.html]
        A[Auth Service<br/>:8081]
        V[Video Service<br/>:8082<br/>orquestrador da Saga]
        W[Processor Service<br/>N réplicas × 2-4 consumidores]
    end
    subgraph Infra[Infraestrutura local]
        PG[(PostgreSQL<br/>schemas auth, video, processor)]
        R[(Redis)]
        MQ{{RabbitMQ<br/>filas + DLQs}}
        S3[(MinIO / S3<br/>videos e zips)]
        M[Mailpit / SMTP]
    end
    subgraph Obs[Observabilidade]
        PR[Prometheus]
        G[Grafana]
    end

    U --> P
    P -- cadastro / login --> A
    P -- REST + JWT --> V
    U -- PUT/GET URL pré-assinada --> S3
    V -- JWKS --> A
    A --> PG
    A --> R
    A -- e-mail --> M
    V --> PG
    V --> R
    V --> S3
    V -- video.processar --> MQ
    MQ -- video.processar --> W
    W -- video.eventos --> MQ
    MQ -- video.eventos --> V
    V -- video.notificacao --> MQ
    MQ -- video.notificacao --> A
    W --> S3
    W --> PG
    PR -. /actuator/prometheus .-> A
    PR -. /actuator/prometheus .-> V
    PR -. cada réplica .-> W
    PR -. filas .-> MQ
    G --> PR
```

- **Upload direto ao armazenamento:** o arquivo não passa pelo Video Service. O navegador envia o vídeo para a URL pré-assinada do MinIO, e o serviço só confere o tamanho e enfileira o pedido.
- **Cada serviço é dono dos seus dados:** um schema e um usuário de banco por serviço, sem acesso cruzado.
- **Comunicação:** REST síncrono só entre navegador e APIs (e a busca da JWKS); entre os serviços, tudo passa pelo RabbitMQ.

Detalhes: [visão geral](docs/arquitetura/visao-geral.md), [escalabilidade e resiliência](docs/arquitetura/escalabilidade-resiliencia.md), [segurança](docs/arquitetura/seguranca.md) e [contrato das mensagens](docs/arquitetura/contrato-mensagens.md).

## 5. Saga orquestrada

O Video Service é o dono do status e conduz a Saga. O Processor só processa e responde com eventos; o Auth só envia o e-mail.

```mermaid
sequenceDiagram
    autonumber
    actor U as Usuário
    participant V as Video Service
    participant S3 as MinIO
    participant Q as RabbitMQ
    participant W as Processor
    participant A as Auth Service
    U->>V: POST /videos (JWT)
    V-->>U: 201 AGUARDANDO_UPLOAD + uploadUrl
    U->>S3: PUT do arquivo (URL pré-assinada)
    U->>V: POST /videos/{id}/upload-concluido
    V->>S3: confere o arquivo e o tamanho
    V->>Q: video.processar (status NA_FILA)
    Q->>W: video.processar
    W->>Q: video.processamento.iniciado
    Q->>V: PROCESSANDO
    W->>S3: baixa o vídeo, ffmpeg, envia o ZIP
    alt sucesso
        W->>Q: video.processamento.concluido
        Q->>V: CONCLUIDO (objetoZip, quantidadeFrames)
        U->>V: GET /videos/{id}/download
        V-->>U: link pré-assinado do ZIP
    else vídeo inválido ou tentativas esgotadas
        W->>Q: video.processamento.falhou (motivo)
        Q->>V: ERRO
        V->>Q: video.notificar.erro
        Q->>A: video.notificar.erro
        A-->>U: e-mail "erro ao processar"
    end
```

```mermaid
stateDiagram-v2
    [*] --> AGUARDANDO_UPLOAD: POST /videos
    AGUARDANDO_UPLOAD --> NA_FILA: upload confirmado
    NA_FILA --> PROCESSANDO: iniciado
    PROCESSANDO --> CONCLUIDO: concluido
    PROCESSANDO --> ERRO: falhou
    NA_FILA --> CONCLUIDO: concluido antes do iniciado
    NA_FILA --> ERRO: falhou antes do iniciado
    CONCLUIDO --> [*]
    ERRO --> [*]: e-mail ao usuário
```

Eventos repetidos ou fora de ordem são ignorados (idempotência por `messageId` e pela transição de status). Detalhes em [docs/arquitetura/saga.md](docs/arquitetura/saga.md).

## 6. Clean Architecture e SOLID

Os 3 serviços seguem os mesmos 4 anéis da Fase 4 ([ADR-001](docs/adr/ADR-001-clean-architecture.md)):

| Anel | Conteúdo | Pode depender de |
|---|---|---|
| `domain` | Entidades e regras puras (`Video`, `StatusVideo`, `PoliticaUpload`, `Usuario`, `Email`) | nada |
| `usecase` | Casos de uso (`SolicitarUpload`, `ConfirmarUpload`, `TratarEventoProcessamento`, `ProcessarVideo`, `AutenticarUsuario`) e portas | `domain` |
| `adapter` | Web, JPA, Redis, RabbitMQ, S3, SMTP, ffmpeg, ZIP | `usecase`, `domain` |
| `infrastructure` | Configuração do Spring e montagem dos casos de uso | todos |

- **ArchUnit no build:** `domain` e `usecase` não podem importar Spring, JPA nem Servlet.
- **S:** um caso de uso por classe.
- **O:** trocar MinIO por S3 ou RabbitMQ por SQS é escrever um adaptador novo.
- **L:** os fakes dos testes substituem os adaptadores reais.
- **I:** portas pequenas (`ArmazenamentoVideos`, `ExtratorFrames`, `Compactador`, `PublicadorMensagens`).
- **D:** casos de uso recebem as portas pelo construtor.

## 7. Tecnologias

| Área | Tecnologia |
|---|---|
| Linguagem e framework | Java 21, Spring Boot 3.5, Maven |
| Segurança | Spring Security, BCrypt, JWT RS256 + JWKS (Nimbus), limite de tentativas no Redis |
| Persistência | PostgreSQL 16 + Flyway, Redis 7 |
| Mensageria | RabbitMQ 4 (exchanges direct, filas duráveis, DLX/DLQ, publisher confirms) |
| Arquivos | MinIO com AWS SDK S3 (URLs pré-assinadas) |
| Processamento | ffmpeg (`fps=1`, PNG) e ZIP |
| E-mail | SMTP (Mailpit local) |
| Containers | Docker, Docker Compose, Kubernetes (kind) com HPA |
| Observabilidade | Actuator + Micrometer, Prometheus, Grafana, logs JSON com `correlationId` |
| Testes | JUnit 5, Mockito, ArchUnit, Testcontainers, Cucumber, REST Assured, Postman/Newman, k6 |
| Qualidade e segurança | JaCoCo (mínimo 80%), Spotless, SonarCloud, Trivy, Gitleaks, CycloneDX |
| CI/CD | GitHub Actions, imagens no GHCR |

## 8. Executar a solução completa

Pré-requisitos: Docker Desktop e Git. Os comandos são do Windows PowerShell (5.1 ou 7).

```powershell
git clone https://github.com/tiagomiele/videonet-database-infra.git
git clone https://github.com/tiagomiele/videonet-kubernetes-infra.git
cd videonet-kubernetes-infra
Set-ExecutionPolicy -Scope Process -ExecutionPolicy Bypass -Force
.\scripts\subir-local.ps1              # infraestrutura + Auth, Video, 2 Processors, Prometheus e Grafana
.\scripts\verificar-local.ps1          # containers, health checks e alvos do Prometheus
.\scripts\testar-fluxo.ps1             # fluxo completo, incluindo um arquivo corrompido
.\scripts\derrubar-local.ps1 -Limpar   # para tudo e apaga os volumes
```

| Serviço | Endereço |
|---|---|
| Página da demo | http://localhost:8082/ |
| Swagger do Video / do Auth | http://localhost:8082/swagger-ui.html / http://localhost:8081/swagger-ui.html |
| Mailpit (e-mails) | http://localhost:8025 |
| RabbitMQ | http://localhost:15672 |
| MinIO | http://localhost:9001 |
| Prometheus / Grafana | http://localhost:9090 / http://localhost:3000 |

Mais réplicas do Processor: `.\scripts\subir-local.ps1 -Processadores 4`. Kubernetes com HPA: `.\scripts\kind-subir.ps1`. Detalhes no [README do videonet-kubernetes-infra](https://github.com/tiagomiele/videonet-kubernetes-infra#readme).

## 9. Testes e qualidade

| Nível | Onde | O que garante |
|---|---|---|
| Unitários e de arquitetura | Cada serviço (`src/test`) | Regras de domínio, casos de uso com fakes e anéis da Clean Architecture (ArchUnit) |
| Web | `@WebMvcTest` em Auth e Video | Contrato HTTP, RFC 7807, JWT inválido, sem `aud`, vídeo de outro usuário |
| Integração | Testcontainers (PostgreSQL, Redis, RabbitMQ, MinIO, Mailpit) e ffmpeg real | Fluxos com a infraestrutura real, idempotência e DLQ |
| BDD | [Cucumber](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/tests/bdd) (Gherkin em português) | Cadastro e login, vídeo até `CONCLUIDO`, corrompido até `ERRO` com e-mail, vários vídeos, isolamento |
| Contrato da API | [Postman/Newman](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/tests/postman) | Códigos 200/201/202/400/401/403/404/409/422 e fluxo completo |
| Carga | [k6](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/k6/pico-uploads.js) | Pico de uploads sem perda: todos `CONCLUIDO`, DLQs vazias, p95 < 1 s |

| Serviço | Testes | Linhas | Branches |
|---|---:|---:|---:|
| Auth | 63 | 95,7% | 93,3% |
| Video | 59 | 95,6% | 91,4% |
| Processor | 47 | 93,3% | 92,3% |

O build falha abaixo de 80% de cobertura (JaCoCo). Resultados dos testes de ponta a ponta e do pico em [README-requisitos-obrigatorios-fase5.md](README-requisitos-obrigatorios-fase5.md#4-o-projeto-deve-ter-testes-que-garantam-a-sua-qualidade).

## 10. CI/CD

| Repositório | CI (todo push e PR) | CD (`homolog` e `main`) |
|---|---|---|
| Auth, Video, Processor | Spotless, testes + Testcontainers, JaCoCo 80%, SonarCloud, Trivy, Gitleaks, SBOM CycloneDX | Valida e publica a imagem em `ghcr.io/tiagomiele/<serviço>` |
| Database Infra | actionlint, `docker compose config`, PSScriptAnalyzer, smoke test da infraestrutura, Trivy, Gitleaks | — |
| Kubernetes Infra | Validação, kubeconform, smoke test da stack (GHCR), Cucumber + Newman + k6, kind com HPA, Trivy, Gitleaks | — |

Fluxo de branches em todos os repositórios: `feature` → PR para `homolog` → PR de `homolog` para `main`. As actions são fixadas por SHA.

## 11. Observabilidade

- **Métricas:** cada serviço expõe `/actuator/prometheus`. O Prometheus descobre cada réplica do Processor pelo DNS do Docker e lê as filas do RabbitMQ.
- **Dashboard VideoNet (Grafana):**
  - serviços no ar, fila `video.processar`, DLQs e consumidores;
  - concluídos e falhas por minuto;
  - duração do processamento (p50/p95);
  - trabalho por réplica, requisições HTTP, erros 5xx, heap e CPU.
- **Rastreio:** logs JSON com `correlationId` (o id do vídeo) em todos os serviços e no cabeçalho `X-Correlation-Id`.

![Dashboard VideoNet no Grafana](docs/evidencias/05-grafana-dashboard.png)

## 12. Evolução futura para a AWS

Nesta fase tudo roda localmente. A arquitetura já separa as tecnologias em adaptadores, então a ida para a AWS troca configuração e, em alguns casos, um adaptador ([ADR-004](docs/adr/ADR-004-execucao-local-compose-kind.md)):

| Local | AWS |
|---|---|
| Docker Compose / kind | Amazon EKS (ou ECS Fargate) |
| HPA por CPU | HPA + KEDA pela profundidade da fila |
| PostgreSQL / Redis | Amazon RDS for PostgreSQL / ElastiCache for Redis |
| RabbitMQ | Amazon MQ for RabbitMQ (sem mudar código) ou SQS com DLQ (novo adaptador) |
| MinIO | Amazon S3 (o código já usa o AWS SDK S3) |
| Mailpit | Amazon SES |
| Prometheus / Grafana | Amazon Managed Service for Prometheus / Amazon Managed Grafana |
| `.env` / Secret | AWS Secrets Manager |
| Página e APIs em portas locais | CloudFront + ALB, e um API Gateway validando o mesmo JWKS |

## 13. Video Service (este repositório)

Upload por URL pré-assinada, confirmação e envio do comando `video.processar`; dono do status dos vídeos e orquestrador da Saga (consome `video.eventos`); listagem por usuário com cache Redis, link de download do ZIP e página HTML da demonstração.

### Estrutura

```text
src/main/java/br/com/videonet/video
├── domain          # entidades e regras puras (sem frameworks)
├── usecase         # casos de uso, portas (gateways) e contrato das mensagens
├── adapter         # web, persistência, mensageria e integrações
└── infrastructure  # configuração do Spring
```

### API

Todas as rotas `/videos` exigem `Authorization: Bearer <accessToken>` emitido pelo Auth Service (`POST /auth/login`). O token é validado pela JWKS do Auth (`AUTH_JWKS_URL`), conferindo assinatura RS256, validade, `iss` e `aud`. Erros seguem a RFC 7807 (`application/problem+json`).

| Método | Rota | Resposta |
|---|---|---|
| POST | `/videos` | 201 com `id`, `status=AGUARDANDO_UPLOAD`, `uploadUrl` (PUT pré-assinado, 15 min) e `expiraEm`; 400 para formato ou tamanho inválido |
| POST | `/videos/{id}/upload-concluido` | 202 com `NA_FILA` (repetir a chamada não publica de novo); 422 se o arquivo não chegou ou passou do limite |
| GET | `/videos` | Vídeos do usuário do token, do mais recente para o mais antigo (cache Redis de 60 s, limpo a cada mudança) |
| GET | `/videos/{id}` | Detalhes, incluindo `quantidadeFrames` e `motivoErro` |
| GET | `/videos/{id}/download` | Link pré-assinado do ZIP (15 min); 409 se ainda não estiver `CONCLUIDO` |

Vídeo de outro usuário responde 404. O fluxo de mensagens (Saga) está em [docs/arquitetura/contrato-mensagens.md](docs/arquitetura/contrato-mensagens.md).

```text
AGUARDANDO_UPLOAD → NA_FILA → PROCESSANDO → CONCLUIDO | ERRO   (ERRO publica video.notificar.erro)
```

### Página da demonstração

`http://localhost:8082/` (sem build): cadastro e login no Auth, envio de um ou vários arquivos de uma vez (seleção múltipla, cada um direto ao MinIO, até 4 em paralelo; o link pré-assinado é pedido quando cada envio começa), lista atualizada a cada 5 s e botão de download quando `CONCLUIDO`. O token fica no `sessionStorage` da aba. O Auth precisa liberar a origem da página em `AUTH_CORS_ORIGENS`.

### Como executar (PowerShell)

Pré-requisitos: JDK 21, Docker Desktop e a infraestrutura do [videonet-database-infra](https://github.com/tiagomiele/videonet-database-infra) no ar (`.\scripts\subir.ps1`). O Auth Service deve estar na porta 8081.

```powershell
.\mvnw.cmd spotless:apply verify   # formata, testa (Testcontainers) e valida a cobertura
$env:SERVER_PORT = "8082"
.\mvnw.cmd spring-boot:run
```

Ou com Docker, na rede da infraestrutura:

```powershell
docker build -t videonet-video-service .
docker run --rm --network videonet -p 127.0.0.1:8082:8080 `
  -e DB_HOST=postgres -e REDIS_HOST=redis -e RABBITMQ_HOST=rabbitmq `
  -e MINIO_URL=http://minio:9000 -e MINIO_URL_PUBLICA=http://localhost:9000 `
  -e AUTH_JWKS_URL=http://host.docker.internal:8081/.well-known/jwks.json `
  videonet-video-service
```

| Endpoint | Descrição |
|---|---|
| http://localhost:8082/ | Página da demonstração |
| http://localhost:8082/swagger-ui.html | Documentação da API (botão **Authorize** recebe o token) |
| http://localhost:8082/actuator/health | Health check (liveness/readiness em `/actuator/health/*`) |
| http://localhost:8082/actuator/prometheus | Métricas para o Prometheus |

#### Variáveis de ambiente

Os padrões apontam para a infraestrutura local (`localhost` e as credenciais do `.env.example` do `videonet-database-infra`).

| Variável | Padrão | Uso |
|---|---|---|
| `DB_HOST`, `DB_PORTA`, `DB_NOME`, `DB_USUARIO`, `DB_SENHA` | `localhost`, `5432`, `videonet`, `videonet_video`, local | PostgreSQL (schema `video`, Flyway) |
| `REDIS_HOST`, `REDIS_PORTA`, `REDIS_SENHA` | `localhost`, `6379`, local | Cache da lista |
| `RABBITMQ_HOST`, `RABBITMQ_PORTA`, `RABBITMQ_USUARIO`, `RABBITMQ_SENHA`, `RABBITMQ_VHOST` | `localhost`, `5672`, `videonet`, local, `videonet` | Comandos, eventos e notificações |
| `MINIO_URL` | `http://localhost:9000` | Endereço do MinIO usado pelo serviço |
| `MINIO_URL_PUBLICA` | igual a `MINIO_URL` | Endereço que o navegador alcança; entra na assinatura das URLs |
| `MINIO_ACCESS_KEY`, `MINIO_SECRET_KEY` | `videonet-app`, local | Usuário da aplicação no MinIO |
| `MINIO_BUCKET_VIDEOS`, `MINIO_BUCKET_ZIPS` | `videonet-videos`, `videonet-zips` | Buckets |
| `AUTH_JWKS_URL` | `http://localhost:8081/.well-known/jwks.json` | Chave pública do Auth |
| `JWT_EMISSOR`, `JWT_AUDIENCIA` | `videonet-auth-service`, `videonet` | `iss` e `aud` exigidos no token |
| `AUTH_URL_PUBLICA` | `http://localhost:8081` | Endereço do Auth usado pela página |
| `UPLOAD_EXTENSOES` | `mp4,avi,mov,mkv,webm` | Formatos aceitos |
| `UPLOAD_TAMANHO_MAXIMO` | `500MB` | Limite por arquivo |
| `UPLOAD_VALIDADE_URL`, `DOWNLOAD_VALIDADE_URL` | `15m` | Validade das URLs pré-assinadas |
| `CACHE_LISTA_VALIDADE` | `60s` | Validade do cache da lista |
| `EVENTOS_CONSUMIDORES` | `2-5` | Consumidores de `video.eventos` por réplica |

Os eventos de `video.eventos` têm 3 tentativas (1 s, 2 s); depois vão para `video.eventos.dlq`.

## 14. Documentação e decisões

| Documento | Conteúdo |
|---|---|
| [README-requisitos-obrigatorios-fase5.md](README-requisitos-obrigatorios-fase5.md) | Cada requisito do enunciado com a implementação e a evidência |
| [docs/arquitetura/visao-geral.md](docs/arquitetura/visao-geral.md) | Componentes, responsabilidades e dados de cada serviço |
| [docs/arquitetura/saga.md](docs/arquitetura/saga.md) | Saga orquestrada, máquina de status e tratamento de falhas |
| [docs/arquitetura/contrato-mensagens.md](docs/arquitetura/contrato-mensagens.md) | Envelope, exchanges, filas, DLQs e payloads |
| [docs/arquitetura/escalabilidade-resiliencia.md](docs/arquitetura/escalabilidade-resiliencia.md) | Picos, concorrência, retry, DLQ, idempotência, réplicas e HPA |
| [docs/arquitetura/seguranca.md](docs/arquitetura/seguranca.md) | Cadastro, login, JWT, isolamento por usuário e proteções |
| [docs/adr](docs/adr) | ADR-001 Clean Architecture, ADR-002 RabbitMQ + Saga, ADR-003 JWT RS256/JWKS, ADR-004 execução local |
| [docs/evidencias](docs/evidencias/README.md) | Capturas da solução funcionando |
| [docs/roteiro-video.md](docs/roteiro-video.md) | Roteiro da apresentação de até 10 minutos |

## Fluxo de branches

`feature` → PR para `homolog` → PR de `homolog` para `main`. O CI roda em todo push e PR; o CD publica a imagem `ghcr.io/tiagomiele/videonet-video-service` nas branches `homolog` e `main`.
