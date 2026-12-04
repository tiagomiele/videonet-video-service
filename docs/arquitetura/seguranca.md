# Segurança

| Tema | Implementação |
|---|---|
| Usuário e senha | Cadastro e login no Auth Service; senha com BCrypt e limite de 72 bytes |
| Confirmação de e-mail | Link de uso único (24 h, só o hash do token é guardado); login antes de confirmar responde 403 |
| Força bruta | 5 senhas erradas por e-mail ou 30 tentativas por IP em 15 min → 429 com `Retry-After` (contadores no Redis, compartilhados entre réplicas) |
| Token | JWT RS256 de vida curta com `sub`, `email`, `nome`, `iss` e `aud`; chave pública em `/.well-known/jwks.json` ([ADR-003](../adr/ADR-003-jwt-rs256-jwks.md)) |
| Validação no Video | Spring Security Resource Server: assinatura pela JWKS, validade, `iss` e `aud` |
| Isolamento por usuário | Toda consulta filtra pelo `sub` do token; vídeo de outro usuário responde 404 (não revela que existe) |
| Arquivos | URLs pré-assinadas de 15 min; a URL de upload aceita só o tamanho declarado; extensões permitidas e limite de 500 MB |
| Erros | RFC 7807 sem stack trace |
| Infraestrutura | Um usuário de banco por schema; portas só em `127.0.0.1`; imagens rodando sem root (`USER 10001`); Pod Security `restricted` no Kubernetes |
| Segredos | `.env` fora do Git; chave do JWT gerada localmente; Gitleaks no CI |
| Dependências e imagens | Trivy, SonarCloud e SBOM CycloneDX no CI |
| CORS | Origem da página configurável no Auth (`AUTH_CORS_ORIGENS`) |

Os testes cobrem: sem token (401), token inválido (401), token sem `aud` (401), login antes de confirmar (403), senha errada (401), cadastro repetido (409) e vídeo de outro usuário (404), nos testes web de cada serviço, no Cucumber e no Newman.
