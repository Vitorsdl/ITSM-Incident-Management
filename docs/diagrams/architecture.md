# Arquitetura da aplicação

Visão lógica da ITSM Incident Management API V1: monólito modular REST em Java 21 e Spring Boot, com persistência relacional PostgreSQL. O diagrama representa responsabilidades e dependências conceituais, não uma topologia de implantação.

```mermaid
flowchart TD
    C["Cliente HTTP / Swagger"] --> S
    subgraph APP["Monólito modular — Spring Boot"]
        S["Spring Security / filtro JWT"] --> A["Controllers REST"]
        S --> R
        A --> U["Serviços de aplicação"]
        A --> AUTH["Serviço de autenticação / JWT"]
        U --> D["Políticas de domínio"]
        U --> R["Repositórios JPA"]
        U --> H["Histórico transacional"]
        H --> R
        AUTH --> R
        B["Bootstrap administrativo"] --> R
        F["Flyway"]
    end
    R --> P[("PostgreSQL")]
    F --> P
```

## Responsabilidades dos módulos

| Pacote | Responsabilidade |
|---|---|
| `com.itsm.config` | Configuração de segurança, OpenAPI, relógio e tratamento de exceções. |
| `com.itsm.security` | Login, emissão e validação JWT, carregamento de usuários e identificação do ator autenticado. |
| `com.itsm.admin` | Cadastro/consulta de usuários, equipes e categorias; bootstrap do primeiro ADMIN. |
| `com.itsm.incident.api` | Endpoints REST de incidentes. |
| `com.itsm.incident.application` | Orquestração dos casos de uso, transações e registro de histórico. |
| `com.itsm.incident.domain` | Políticas de transição, visibilidade e SLA. |
| `com.itsm.incident.dto` | Contratos de entrada, saída e paginação. |
| `com.itsm.incident.persistence` | Entidades, repositórios e especificações de consulta. |

## Decisões representadas

- A cadeia de segurança permite login, documentação OpenAPI/Swagger e health sem autenticação; as rotas administrativas exigem ADMIN e os demais endpoints exigem autenticação. As permissões contextuais de incidentes são verificadas na aplicação.
- O histórico é gravado na mesma transação da alteração de negócio; o controle otimista utiliza `@Version`. O bloco de histórico representa uma responsabilidade do serviço de incidentes, não um serviço independente.
- Flyway gerencia o esquema; o bootstrap inicial não utiliza senha padrão. PostgreSQL é o banco da execução local padrão; H2 e PostgreSQL também são utilizados nas validações automatizadas, conforme os perfis existentes.
- A V1 permanece encerrada para desenvolvimento e demonstração local, sob as condições D05. O desenho não comprova prontidão para produção.

**Fontes:** [arquitetura e ADRs](../ARCHITECTURE.md), [requisitos](../REQUIREMENTS.md), [`SecurityConfig.java`](../../src/main/java/com/itsm/config/SecurityConfig.java), [`IncidentApplicationService.java`](../../src/main/java/com/itsm/incident/application/IncidentApplicationService.java).

[Voltar ao README](../../README.md)
