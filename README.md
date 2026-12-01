# videonet-video-service

API de vídeos: upload, status por usuário, download e orquestração da Saga de processamento. Faz parte da solução **VideoNet** (Hackathon Fase 5 - SOAT/FIAP), que evolui o processador de vídeos síncrono do projeto base para uma arquitetura de microsserviços com fila, persistência e notificação.

## Papel na solução

- Upload por URL pré-assinada (MinIO), confirmação e envio do comando `video.processar`.
- Dono do status dos vídeos e orquestrador da Saga (consome `video.eventos`).
- Listagem por usuário com cache Redis, link de download do ZIP e página HTML da demonstração.

## Repositórios da solução

| Repositório | Papel |
|---|---|
| [videonet-auth-service](https://github.com/tiagomiele/videonet-auth-service) | Cadastro, login (JWT) e notificação de erro por e-mail |
| [videonet-video-service](https://github.com/tiagomiele/videonet-video-service) | API de vídeos, status e orquestração da Saga |
| [videonet-processor-service](https://github.com/tiagomiele/videonet-processor-service) | Extração de frames com ffmpeg e geração do ZIP |
| [videonet-database-infra](https://github.com/tiagomiele/videonet-database-infra) | PostgreSQL, Redis, RabbitMQ, MinIO e Mailpit locais |
| [videonet-kubernetes-infra](https://github.com/tiagomiele/videonet-kubernetes-infra) | Stack completa, observabilidade e manifests Kubernetes |

## Stack

Java 21, Spring Boot 3.5, Maven, Clean Architecture (4 anéis validados com ArchUnit), Actuator + Prometheus, OpenAPI (Swagger), logs JSON com `correlationId`, JaCoCo (mínimo 80%), Spotless, SonarCloud, Trivy, Gitleaks e imagem Docker publicada no GHCR.

## Estrutura

```text
src/main/java/br/com/videonet/video
├── domain          # entidades e regras puras (sem frameworks)
├── usecase         # casos de uso, portas (gateways) e contrato das mensagens
├── adapter         # web, persistência, mensageria e integrações
└── infrastructure  # configuração do Spring
```

## API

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

## Página da demonstração

`http://localhost:8082/` (sem build): cadastro e login no Auth, envio do arquivo direto ao MinIO, lista atualizada a cada 5 s e botão de download quando `CONCLUIDO`. O token fica no `sessionStorage` da aba. O Auth precisa liberar a origem da página em `AUTH_CORS_ORIGENS`.

## Como executar (PowerShell)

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

### Variáveis de ambiente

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

## Fluxo de branches

`feature` → PR para `homolog` → PR de `homolog` para `main`. O CI roda em todo push e PR; o CD publica a imagem `ghcr.io/tiagomiele/videonet-video-service` nas branches `homolog` e `main`.
