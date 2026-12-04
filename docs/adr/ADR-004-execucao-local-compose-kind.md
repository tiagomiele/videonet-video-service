# ADR-004 - Execução local com Docker Compose e kind, AWS como evolução

**Status:** aceito

## Contexto
O enunciado recomenda Docker + Kubernetes ou Docker Compose e não exige nuvem. A demonstração precisa rodar em uma máquina com Windows e Docker Desktop, sem custo e sem credenciais de nuvem, e o avaliador precisa conseguir subir tudo sozinho.

## Decisão
- **Caminho principal:** Docker Compose. Um script PowerShell sobe a infraestrutura (`videonet-database-infra`) e a aplicação (`videonet-kubernetes-infra`) com as imagens do GHCR.
- **Kubernetes opcional:** os mesmos serviços em manifests para kind, com HPA do Processor (2 a 6 réplicas) e PodDisruptionBudget.
- **Equivalentes locais** dos serviços gerenciados: MinIO no lugar do S3 (mesmo AWS SDK), Mailpit no lugar do SES, RabbitMQ no lugar do Amazon MQ/SQS.
- **AWS só documentada** como evolução, sem Terraform nesta fase.

## Consequências
- Qualquer pessoa sobe a solução com Docker e um comando; o CI faz o mesmo em cada PR.
- A troca para a AWS é de configuração (RDS, ElastiCache, Amazon MQ, S3, SES) ou de um adaptador novo (SQS), sem tocar no domínio nem nos casos de uso.
- O HPA por CPU é uma aproximação: na AWS, o KEDA escalaria o Processor pela profundidade da fila.
- Não há alta disponibilidade real da infraestrutura local (uma instância de cada componente).
