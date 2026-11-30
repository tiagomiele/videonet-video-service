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

## Como executar (PowerShell)

Pré-requisitos: JDK 21 e Docker Desktop.

```powershell
.\mvnw.cmd spotless:apply verify   # formata, testa e valida a cobertura
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Ou com Docker:

```powershell
docker build -t videonet-video-service .
docker run --rm -p 127.0.0.1:8080:8080 videonet-video-service
```

| Endpoint | Descrição |
|---|---|
| http://localhost:8080/swagger-ui.html | Documentação da API |
| http://localhost:8080/actuator/health | Health check (liveness/readiness em `/actuator/health/*`) |
| http://localhost:8080/actuator/prometheus | Métricas para o Prometheus |

## Fluxo de branches

`feature` → PR para `homolog` → PR de `homolog` para `main`. O CI roda em todo push e PR; o CD publica a imagem `ghcr.io/tiagomiele/videonet-video-service` nas branches `homolog` e `main`.
