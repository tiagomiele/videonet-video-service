# ADR-001 - Clean Architecture com 4 anéis

**Status:** aceito

## Contexto
O projeto base é um único `main.go` com HTTP, ffmpeg, ZIP e disco misturados. A Fase 5 exige escalabilidade e testes. Além disso, a infraestrutura local (RabbitMQ, MinIO, Mailpit) deve poder ser trocada no futuro (SQS, S3, SES) sem refatorar o negócio.

## Decisão
Cada serviço segue os 4 anéis da Fase 4:
- `domain`: entidades e regras puras;
- `usecase`: casos de uso e portas (gateways);
- `adapter`: web, JPA, RabbitMQ, MinIO, SMTP, ffmpeg;
- `infrastructure`: configuração do Spring.

O `ArchUnit` valida as dependências no build e impede `domain` e `usecase` de depender de Spring, JPA ou Servlet. Os princípios SOLID guiam o desenho:
- uma responsabilidade por caso de uso;
- portas pequenas e específicas;
- injeção de dependência por construtor.

## Consequências
- Trocar a tecnologia é escrever um novo adaptador; domínio e casos de uso ficam intactos.
- Testes unitários rodam sem Spring e sem containers.
- Há mais classes e mapeamentos entre os anéis do que em um código em camadas simples.
