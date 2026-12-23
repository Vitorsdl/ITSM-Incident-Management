# Modelo entidade-relacionamento

Esquema físico PostgreSQL da V1 após as migrações Flyway V1 e V2. A migração V2 é uma evolução do esquema da mesma versão funcional, não uma nova versão do produto.

```mermaid
erDiagram
    users ||--o{ user_teams : integra
    teams ||--o{ user_teams : possui
    teams ||..o{ incident_categories : atende
    users ||..o{ incidents : solicita
    users o|..o{ incidents : tecnico
    teams ||..o{ incidents : responsavel
    incident_categories ||..o{ incidents : classifica
    incidents ||..o{ incident_history : registra
    users ||..o{ incident_history : autoria

    teams {
        UUID id PK
        VARCHAR(120) name UK
        BOOLEAN active
    }
    users {
        UUID id PK
        VARCHAR(80) username UK
        VARCHAR(254) email UK
        VARCHAR(160) display_name
        VARCHAR(100) password_hash
        VARCHAR(20) role
        BOOLEAN active
    }
    user_teams {
        UUID user_id PK, FK
        UUID team_id PK, FK
    }
    incident_categories {
        UUID id PK
        VARCHAR(120) name UK
        BOOLEAN active
        UUID team_id FK
    }
    incidents {
        UUID id PK
        VARCHAR(200) title
        VARCHAR(10000) description
        UUID requester_id FK
        UUID category_id FK
        VARCHAR(20) priority
        VARCHAR(30) status
        UUID responsible_team_id FK
        UUID assigned_technician_id FK "Opcional"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
        TIMESTAMPTZ sla_started_at
        TIMESTAMPTZ sla_due_at
        VARCHAR(2000) solution "Opcional"
        BIGINT version
        TIMESTAMPTZ closed_at "Opcional"
    }
    incident_history {
        UUID id PK
        UUID incident_id FK
        VARCHAR(40) event_type
        UUID author_id FK
        TIMESTAMPTZ occurred_at
        JSONB previous_values
        JSONB new_values
        VARCHAR(2000) justification "Opcional"
    }
```

## Cardinalidades e integridade

- `user_teams` representa a relação N:N entre usuários e equipes, com chave primária composta (`user_id`, `team_id`). Linhas contínuas representam relações identificadoras; linhas tracejadas, relações não identificadoras.
- Cada categoria referencia uma equipe; cada incidente tem um solicitante, uma categoria e uma equipe responsável obrigatórios, e no máximo um técnico atribuído. A categoria define a equipe inicial; a transferência posterior obedece a RB03. A elegibilidade do técnico é validada na aplicação.
- Cada evento de histórico pertence a um incidente e tem um autor. O banco permite zero ou mais eventos por incidente; a aplicação registra a abertura e demais alterações auditáveis de forma transacional.
- `PK`: chave primária; `FK`: chave estrangeira; `UK`: unicidade. Todas as colunas são `NOT NULL` ou fazem parte de uma chave primária, exceto as quatro marcadas como opcionais.
- Os `CHECK` restringem papéis (`USER`, `TECHNICIAN`, `MANAGER`, `ADMIN`), prioridades (`CRITICAL`, `HIGH`, `MEDIUM`, `LOW`), estados do incidente, tipos de evento e a janela `sla_due_at >= sla_started_at`.
- `active` tem valor padrão `TRUE`; `version` tem padrão `0` e suporta o controle otimista na aplicação; `previous_values` e `new_values` têm padrão JSONB `{}`.
- `closed_at` foi adicionado pela migração V2, que preenche incidentes já fechados com a última data de `INCIDENT_CLOSED` ou, na ausência desse evento, `updated_at`.

## Índices secundários

| Tabela | Colunas (na ordem do índice) |
|---|---|
| `incidents` | `requester_id`, `created_at DESC` |
| `incidents` | `responsible_team_id`, `created_at DESC` |
| `incidents` | `assigned_technician_id`, `created_at DESC` |
| `incidents` | `status`, `created_at DESC` |
| `incident_history` | `incident_id`, `occurred_at DESC` |

**Fontes:** [migração V1](../../src/main/resources/db/migration/V1__create_incident_management_schema.sql), [migração V2](../../src/main/resources/db/migration/V2__record_incident_closure_time.sql), [regras de negócio](../BUSINESS_RULES.md), [arquitetura](../ARCHITECTURE.md).

[Voltar ao README](../../README.md)
