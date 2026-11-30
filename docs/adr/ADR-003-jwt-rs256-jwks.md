# ADR-003 - Autenticação com JWT RS256 e JWKS

**Status:** aceito

## Contexto
O PDF exige proteger o sistema com usuário e senha. Na Fase 4, o login ficava numa Lambda. Na Fase 5, tudo roda localmente e o mesmo container precisa servir no futuro em Kubernetes.

## Decisão
- O `videonet-auth-service` (Spring Boot) faz o cadastro e o login.
- As senhas são guardadas com BCrypt.
- O login emite um JWT RS256 de vida curta, com `sub` (id do usuário), `email`, `iss` e `aud`.
- A chave pública é publicada em `/.well-known/jwks.json`.
- O `videonet-video-service` valida o token como Resource Server do Spring Security, buscando a chave no JWKS. A chave privada não sai do Auth Service.
- Cada usuário só vê os próprios vídeos (`usuarioId` = `sub` do token).

## Consequências
- Serviços desacoplados: não há segredo compartilhado (diferente do HS256), e a troca de chave não exige novo deploy dos consumidores.
- Futuramente, o mesmo JWKS pode ser usado por um API Gateway na AWS.
- Não há refresh token nem revogação nesta fase; a validade curta reduz o risco.
