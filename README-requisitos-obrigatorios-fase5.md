# Evidências de atendimento aos requisitos — VideoNet (Hackathon Fase 5)

Cada item do enunciado com a implementação e a evidência. A documentação central está no [README](README.md).

## Índice

- [Projetos da solução](#projetos-da-solução)
- [Requisitos funcionais](#requisitos-funcionais)
- [Requisitos técnicos](#requisitos-técnicos)
- [Stack tecnológica](#stack-tecnológica)
- [Entregáveis](#entregáveis)

## Projetos da solução

| Projeto | Repositório | Papel |
|---|---|---|
| Auth Service | [videonet-auth-service](https://github.com/tiagomiele/videonet-auth-service) | Cadastro, confirmação de e-mail, login JWT RS256/JWKS, e-mail de erro |
| Video Service | [videonet-video-service](https://github.com/tiagomiele/videonet-video-service) | API de vídeos, status, Saga, página da demo e documentação central |
| Processor Service | [videonet-processor-service](https://github.com/tiagomiele/videonet-processor-service) | ffmpeg, ZIP, idempotência, retry e DLQ |
| Database Infra | [videonet-database-infra](https://github.com/tiagomiele/videonet-database-infra) | PostgreSQL, Redis, RabbitMQ, MinIO e Mailpit, com scripts de criação |
| Kubernetes Infra | [videonet-kubernetes-infra](https://github.com/tiagomiele/videonet-kubernetes-infra) | Stack completa, observabilidade, Kubernetes com HPA e testes de ponta a ponta |

## Requisitos funcionais

### 1. Processar mais de um vídeo ao mesmo tempo

| Implementação | Evidência |
|---|---|
| Fila `video.processar` consumida por N réplicas do Processor × 2 a 4 consumidores ([`ComandosProcessamentoListener`](https://github.com/tiagomiele/videonet-processor-service/blob/main/src/main/java/br/com/videonet/processor/adapter/mensageria/ComandosProcessamentoListener.java), [`RabbitConfig`](https://github.com/tiagomiele/videonet-processor-service/blob/main/src/main/java/br/com/videonet/processor/infrastructure/config/RabbitConfig.java)) | Cenário Cucumber "Vários vídeos enviados ao mesmo tempo" ([`processamento.feature`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/bdd/src/test/resources/funcionalidades/processamento.feature)) |
| Réplicas: `subir-local.ps1 -Processadores N` (Compose) e HPA 2–6 ([`k8s/app`](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/k8s/app)) | Painel "Processamentos por réplica" ([Grafana](docs/evidencias/05-grafana-dashboard.png)) e [alvos do Prometheus](docs/evidencias/04-prometheus-alvos.png) com cada réplica |

### 2. Em caso de picos, não perder requisições

| Implementação | Evidência |
|---|---|
| Fila durável, mensagens persistentes, publisher confirms, `ack` manual no fim, retry e DLQ ([`definitions.json`](https://github.com/tiagomiele/videonet-database-infra/blob/main/rabbitmq/definitions.json), [contrato](docs/arquitetura/contrato-mensagens.md)) | Teste k6 [`pico-uploads.js`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/k6/pico-uploads.js): 30 usuários e 60 uploads simultâneos, todos `CONCLUIDO`, DLQs vazias, 0% de falhas HTTP |
| Upload direto ao MinIO e API que só enfileira ([`ConfirmarUpload`](src/main/java/br/com/videonet/video/usecase/video/ConfirmarUpload.java)) | No CI, k6 com 10 usuários e 20 uploads em cada PR ([execução](https://github.com/tiagomiele/videonet-kubernetes-infra/actions/runs/47328345777)) |
| Idempotência por `messageId` nos 3 serviços | [Filas e DLQs vazias depois do pico](docs/evidencias/03-rabbitmq-filas-dlq.png); detalhes em [escalabilidade e resiliência](docs/arquitetura/escalabilidade-resiliencia.md) |

### 3. Sistema protegido por usuário e senha

| Implementação | Evidência |
|---|---|
| Cadastro com confirmação de e-mail, BCrypt e login ([`CadastrarUsuario`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/usecase/usuario/CadastrarUsuario.java), [`AutenticarUsuario`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/usecase/usuario/AutenticarUsuario.java)) | Cenários Cucumber de [`autenticacao.feature`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/bdd/src/test/resources/funcionalidades/autenticacao.feature) (403 antes de confirmar, 401 com senha errada, 409 repetido) |
| JWT RS256 + JWKS ([`JwtEmissorToken`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/adapter/seguranca/JwtEmissorToken.java), [`SegurancaConfig`](src/main/java/br/com/videonet/video/infrastructure/config/SegurancaConfig.java)) | [`seguranca.feature`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/bdd/src/test/resources/funcionalidades/seguranca.feature): 401 sem token e com token inválido, 404 para vídeo de outro usuário |
| Limite de tentativas no Redis ([`LimitadorTentativasRedis`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/adapter/seguranca/LimitadorTentativasRedis.java)) | [Swagger do Auth](docs/evidencias/07-swagger-auth.png) e [segurança](docs/arquitetura/seguranca.md) |

### 4. Listagem de status dos vídeos de um usuário

| Implementação | Evidência |
|---|---|
| `GET /videos` filtrado pelo `sub` do token, cache Redis de 60 s ([`ListarVideos`](src/main/java/br/com/videonet/video/usecase/video/ListarVideos.java), [`CacheVideosRedis`](src/main/java/br/com/videonet/video/adapter/cache/CacheVideosRedis.java)) | [Página da demo](docs/evidencias/01-pagina-demo-lista-status.png) com `CONCLUIDO` e `ERRO` |
| Página com lista atualizada a cada 5 s ([`index.html`](src/main/resources/static/index.html)) | [Swagger do Video](docs/evidencias/08-swagger-video.png); requisição "Lista do usuário" na [coleção Postman](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/tests/postman/videonet.postman_collection.json) |

### 5. Notificação do usuário em caso de erro

| Implementação | Evidência |
|---|---|
| Evento `falhou` → `ERRO` → `video.notificar.erro` ([`TratarEventoProcessamento`](src/main/java/br/com/videonet/video/usecase/saga/TratarEventoProcessamento.java)) | [E-mail de erro no Mailpit](docs/evidencias/02-mailpit-email-erro.png) |
| E-mail pelo Auth ([`NotificarErroProcessamento`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/usecase/notificacao/NotificarErroProcessamento.java), [`SmtpEnviadorEmail`](https://github.com/tiagomiele/videonet-auth-service/blob/main/src/main/java/br/com/videonet/auth/adapter/email/SmtpEnviadorEmail.java)) | Cenário Cucumber "Arquivo corrompido termina em ERRO e o usuário é avisado por e-mail" |

## Requisitos técnicos

### 1. O sistema deve persistir os dados

| Implementação | Evidência |
|---|---|
| PostgreSQL com um schema por serviço e Flyway ([`01-schemas.sql`](https://github.com/tiagomiele/videonet-database-infra/blob/main/sql/01-schemas.sql), migrations do [Auth](https://github.com/tiagomiele/videonet-auth-service/tree/main/src/main/resources/db/migration), do [Video](src/main/resources/db/migration) e do [Processor](https://github.com/tiagomiele/videonet-processor-service/tree/main/src/main/resources/db/migration)) | Testes de integração com Testcontainers em cada serviço |
| MinIO para vídeos e ZIPs, Redis para cache e tentativas | Volumes Docker nomeados no [Compose](https://github.com/tiagomiele/videonet-database-infra/blob/main/compose/docker-compose.yml) |

### 2. Arquitetura que permita escalar

| Implementação | Evidência |
|---|---|
| Serviços stateless, fila entre API e worker, upload direto ao armazenamento | [Escalabilidade e resiliência](docs/arquitetura/escalabilidade-resiliencia.md) |
| Réplicas no Compose e HPA no Kubernetes ([`k8s/app`](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/k8s/app)) | Job "Kind smoke test (HPA)" no [CI](https://github.com/tiagomiele/videonet-kubernetes-infra/actions/runs/47328345777) |
| Equivalência futura com a AWS | [README, seção 12](README.md#12-evolução-futura-para-a-aws) e [ADR-004](docs/adr/ADR-004-execucao-local-compose-kind.md) |

### 3. Projeto versionado no GitHub

Os 5 repositórios estão listados em [Projetos da solução](#projetos-da-solução). Fluxo `feature` → PR para `homolog` → PR para `main`, com CI obrigatório e revisão em cada PR.

### 4. O projeto deve ter testes que garantam a sua qualidade

| Nível | Evidência |
|---|---|
| Unitários, ArchUnit, `@WebMvcTest` e Testcontainers | Auth: 63 testes, 95,7% das linhas / 93,3% dos branches. Video: 59 testes, 95,6% / 91,4%. Processor: 47 testes, 93,3% / 92,3%. O build falha abaixo de 80% (JaCoCo) |
| BDD (Cucumber) | 9 de 9 cenários ([relatório](docs/evidencias/06-cucumber-relatorio.png), [features](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/tests/bdd/src/test/resources/funcionalidades)) |
| Contrato da API (Newman) | 24 requisições, 23 asserções, 0 falhas ([coleção](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/tests/postman)) |
| Carga (k6) | 60 uploads simultâneos sem perda ([escalabilidade](docs/arquitetura/escalabilidade-resiliencia.md#evidência-do-pico)) |
| Análise estática | SonarCloud, Spotless, Trivy e Gitleaks em cada PR |

### 5. CI/CD da aplicação

| Repositório | CI | CD |
|---|---|---|
| Auth | [execução](https://github.com/tiagomiele/videonet-auth-service/actions/runs/47172619545) | [imagem no GHCR](https://github.com/tiagomiele/videonet-auth-service/actions/runs/47172619345) |
| Video | [execução](https://github.com/tiagomiele/videonet-video-service/actions/runs/47172634044) | [imagem no GHCR](https://github.com/tiagomiele/videonet-video-service/actions/runs/47172633934) |
| Processor | [execução](https://github.com/tiagomiele/videonet-processor-service/actions/runs/47325586381) | [imagem no GHCR](https://github.com/tiagomiele/videonet-processor-service/actions/runs/47325586522) |
| Database Infra | [execução](https://github.com/tiagomiele/videonet-database-infra/actions/runs/46641580971) | — |
| Kubernetes Infra | [execução](https://github.com/tiagomiele/videonet-kubernetes-infra/actions/runs/47328345777) (smoke da stack, Cucumber, Newman, k6 e kind) | — |

## Stack tecnológica

| Recomendado | Utilizado |
|---|---|
| Docker + Kubernetes ou Docker Compose | Docker Compose (caminho principal) e Kubernetes no kind com HPA |
| RabbitMQ, Kafka ou similar | RabbitMQ 4 com DLX/DLQ |
| PostgreSQL + Redis | PostgreSQL 16 + Redis 7 |
| Prometheus + Grafana | Prometheus + Grafana com dashboard provisionado ([captura](docs/evidencias/05-grafana-dashboard.png)) |
| GitHub Actions | GitHub Actions com imagens no GHCR |

## Entregáveis

| Entregável | Onde |
|---|---|
| Documentação da arquitetura | [README central](README.md), [visão geral](docs/arquitetura/visao-geral.md), [Saga](docs/arquitetura/saga.md), [contrato das mensagens](docs/arquitetura/contrato-mensagens.md), [escalabilidade](docs/arquitetura/escalabilidade-resiliencia.md), [segurança](docs/arquitetura/seguranca.md) e [ADRs](docs/adr) |
| Script de criação do banco | [`sql/01-schemas.sql`](https://github.com/tiagomiele/videonet-database-infra/blob/main/sql/01-schemas.sql) (schemas e usuários) e as migrations Flyway de cada serviço |
| Scripts dos outros recursos | Filas e DLQs em [`definitions.json`](https://github.com/tiagomiele/videonet-database-infra/blob/main/rabbitmq/definitions.json), buckets no `minio-init` do [Compose](https://github.com/tiagomiele/videonet-database-infra/blob/main/compose/docker-compose.yml), stack em [`compose/docker-compose.yml`](https://github.com/tiagomiele/videonet-kubernetes-infra/blob/main/compose/docker-compose.yml) e manifests em [`k8s/`](https://github.com/tiagomiele/videonet-kubernetes-infra/tree/main/k8s) |
| Link do GitHub dos projetos | [Projetos da solução](#projetos-da-solução) |
| Vídeo de até 10 minutos | [Roteiro](docs/roteiro-video.md) |
