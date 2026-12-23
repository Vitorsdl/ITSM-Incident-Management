# Ciclo de vida dos incidentes

Máquina de estados da V1, conforme RB04 e `IncidentTransitionPolicy`. Os identificadores de status correspondem ao código Java e ao contrato da API.

```mermaid
stateDiagram-v2
    direction TB
    [*] --> OPEN : Abertura
    OPEN --> IN_TRIAGE
    IN_TRIAGE --> IN_PROGRESS
    IN_PROGRESS --> WAITING_FOR_USER
    WAITING_FOR_USER --> IN_PROGRESS
    IN_PROGRESS --> RESOLVED : Solução obrigatória
    RESOLVED --> IN_PROGRESS : Justificativa obrigatória
    RESOLVED --> CLOSED
    CLOSED --> [*]
```

Os pseudoeventos inicial e final não são estados nem transições adicionais da API. `CLOSED` é terminal: se necessário, abra um novo incidente.

## Abertura e autorização

- Na abertura, o solicitante é obtido da identidade autenticada; a categoria ativa determina a equipe inicial. O servidor define `OPEN`, `MEDIUM` e SLA de 8 horas; o técnico é opcional.
- As sete transições do diagrama dependem de autorização: `TECHNICIAN` pode transicionar incidentes da equipe à qual pertence; `MANAGER` e `ADMIN` podem transicionar incidentes; `USER` não pode transicionar. Visibilidade não concede autorização automaticamente.
- Transição não permitida retorna HTTP 409; solução ou justificativa obrigatória ausente retorna HTTP 400; ação não autorizada retorna HTTP 403, conforme o contrato e as validações aplicáveis. A transição e seu evento de histórico compartilham a transação.

## SLA durante o ciclo de vida

| Prioridade | Prazo em horas corridas | Janela de alerta (20%) |
|---|---:|---:|
| `CRITICAL` | 1 h | 12 min |
| `HIGH` | 4 h | 48 min |
| `MEDIUM` | 8 h | 96 min |
| `LOW` | 24 h | 288 min |

- O prazo continua a correr em `WAITING_FOR_USER` e `RESOLVED`; não há pausa automática nem encerramento pelo vencimento.
- Mudança de prioridade reinicia o prazo integral no instante da alteração, com histórico; não se recalcula SLA de incidente fechado.
- Para incidentes não fechados, `slaNearDue` indica o intervalo entre o início da janela de alerta e o vencimento, inclusive. Após o vencimento, `slaBreached` é verdadeiro e `slaNearDue` é falso.
- Conforme D01/RB05, ao fechar, o resultado é avaliado no instante `closedAt`: `slaBreached` só é verdadeiro se `closedAt > slaDueAt`; igualdade cumpre o SLA. `slaNearDue` é sempre falso para incidentes fechados. A passagem do tempo não altera o resultado histórico.

**Fontes:** [regras de negócio RB01–RB06](../BUSINESS_RULES.md), [`IncidentTransitionPolicy.java`](../../src/main/java/com/itsm/incident/domain/IncidentTransitionPolicy.java), [`IncidentVisibilityPolicy.java`](../../src/main/java/com/itsm/incident/domain/IncidentVisibilityPolicy.java), [`SlaPolicy.java`](../../src/main/java/com/itsm/incident/domain/SlaPolicy.java), [`IncidentApplicationService.java`](../../src/main/java/com/itsm/incident/application/IncidentApplicationService.java).

[Voltar ao README](../../README.md)
