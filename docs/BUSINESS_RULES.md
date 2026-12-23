# Regras de negócio — ITSM V1

**Baseline:** CP-01 · 10/12/2026. **Decisões aprovadas:** CP-03 · 10/12/2026 pelo proprietário do projeto. IDs RB preservados.

## RB01 — Abertura
Incidente possui ID único, título, descrição, solicitante, categoria, prioridade, status, equipe, técnico opcional, timestamps, prazo SLA e solução. Categoria ativa determina equipe automaticamente. Solicitante vem da identidade autenticada; status OPEN, prioridade MEDIUM e prazo inicial são definidos pelo servidor. Atribuição inicial é à equipe.

## RB02 — Visibilidade e autorização
| Perfil | Visibilidade | Restrição específica |
|---|---|---|
| USER | Próprios incidentes | Sem operações gerenciais não autorizadas |
| TECHNICIAN | Incidentes de suas equipes | Autoatribuição restrita à equipe e às condições de atribuição |
| MANAGER | Todos | Pode transferir equipe |
| ADMIN | Todos | Pode transferir equipe |

Visibilidade não implica autorização para toda ação. A matriz completa por endpoint deve ser confrontada com o código/testes; não conceder permissões por inferência. Usuários inativos não autenticam. Proibida escalada de privilégios.

## RB03 — Atribuição
No máximo um técnico responsável, integrante da equipe. Técnico pode assumir posteriormente, sem sobrescrever atribuição existente indevidamente. Somente MANAGER/ADMIN transferem equipe. Se o técnico atual não pertence à nova equipe, a transferência exige remoção ou substituição explícita. Rejeitar operação inconsistente sem alteração parcial.

## RB04 — Ciclo de vida
| Origem | Destinos permitidos | Condição adicional |
|---|---|---|
| OPEN | IN_TRIAGE | Autorização |
| IN_TRIAGE | IN_PROGRESS | Autorização |
| IN_PROGRESS | WAITING_FOR_USER, RESOLVED | Solução obrigatória ao resolver |
| WAITING_FOR_USER | IN_PROGRESS | Autorização |
| RESOLVED | CLOSED, IN_PROGRESS | Justificativa obrigatória ao reabrir |
| CLOSED | Nenhum | Novo incidente se necessário |

Qualquer transição fora da tabela é inválida (409). Falta de solução/justificativa obrigatória é entrada inválida (400, correção P03). Não confundir transição permitida com autorização.

## RB05 — SLA
| Prioridade | Prazo | Limite de alerta (20%) |
|---|---:|---:|
| CRITICAL | 1h | 12 min |
| HIGH | 4h | 48 min |
| MEDIUM | 8h | 96 min |
| LOW | 24h | 288 min |

Horas corridas, inclusive feriados, noites e fins de semana. Prazo = instante de início do SLA + duração integral. Alerta quando tempo restante <= 20% da duração vigente. Mudança de prioridade reinicia prazo integral no instante da alteração e registra antes/depois. Vencimento não encerra incidente. Não introduzir pausas sem aprovação. Usar relógio controlável nos testes.

### Decisão aprovada CP-03 — SLA histórico

Responsável: proprietário do projeto. A decisão foi aprovada em 10/12/2026.

- Consolidar `slaBreached` no instante de fechamento.
- Fechamento exatamente no prazo (`closedAt == slaDueAt`) cumpre o SLA e retorna `slaBreached=false`.
- Fechamento posterior ao prazo (`closedAt > slaDueAt`) representa violação e retorna `slaBreached=true`.
- Incidentes fechados sempre retornam `slaNearDue=false`.
- A passagem do tempo após fechar não altera o resultado histórico.
- Todas as demais regras desta seção permanecem inalteradas.

Esta regra tem precedência sobre qualquer descrição histórica conflitante. A implementação observada usa `SlaPolicy.isBreached(dueAt, evaluatedAt)` com comparação estrita `evaluatedAt.isAfter(dueAt)`, `Incident.closedAt` e resposta baseada no instante fechado. Os testes `SlaPolicyTest.evaluatesSlaBreachAtTheHistoricalIncidentClosureTime` e `IncidentSlaClosureIntegrationTest.keepsSlaBreachStateAtClosureInsteadOfReevaluatingClosedIncidentsLater` cobrem os limites temporais e a imutabilidade, inclusive igualdade com o vencimento. Ambos passaram na suíte completa executada em 10/12/2026; ver VALIDATION_REPORT.md.

## RB06 — Histórico
Append-only nas operações normais: autor, instante, ação e valores anteriores/novos. Alteração e histórico na mesma transação. Falha de auditoria deve causar rollback.

## RB07 — Consulta
Filtros por status, prioridade, equipe, técnico e período de criação. Aplicar visibilidade antes da paginação. Máximo 100 itens por página e whitelist de ordenação.

## RB08 — Erros e concorrência
400 entrada inválida; 401 autenticação ausente/inválida; 403 ação proibida; 404 recurso ausente/oculto; 409 transição inválida ou conflito de estado/concorrência; 500 resposta segura. Atualizações concorrentes obsoletas não podem sobrescrever alterações silenciosamente.

## Cenários de aceite prioritários
- Abrir incidente com categoria válida: OPEN, MEDIUM, equipe roteada e prazo de 8h.
- USER tenta consultar incidente alheio: 404 conforme política de ocultação.
- Técnico tenta assumir incidente de outra equipe: operação rejeitada.
- Transferir equipe mantendo técnico incompatível: rejeitar sem alteração parcial.
- Resolver sem solução ou reabrir sem justificativa: 400; transição proibida: 409.
- Alterar prioridade para HIGH: novo prazo de 4h e histórico consistente.
- Falha de auditoria ou conflito concorrente: nenhuma atualização parcial indevida.

## Estado das decisões relacionadas
- **D02 — Escopo administrativo:** bootstrap inicial e cadastro/consulta administrativa de usuários, equipes e categorias compõem o escopo V1 aprovado. Edição, desativação e remoção permanecem explicitamente fora da V1.
- **P01 — Inicialização e bootstrap:** concluído na revalidação standalone CP-04, com execução do JAR, aplicação das migrações Flyway e provisionamento do primeiro ADMIN em PostgreSQL isolado.
- **P02 — Instalação e persistência:** o Compose utiliza volume nomeado gerenciado e preserva o nome legado. A revalidação de 10/12/2026 confirmou a criação de volume isolado novo, a inicialização da API e a persistência após reinício, sem alterar o ambiente original.
- **D01 / P04 — SLA histórico:** aprovado em CP-03. Os testes de fechamento, igualdade com o vencimento e imutabilidade histórica passaram na suíte completa registrada em 10/12/2026.

Não alterar regras consolidadas sem aprovação.

## Decisões finais D05/D06

Em 14/12/2026, o proprietário aprovou D05 para aceitação condicional dos riscos residuais de desenvolvimento/demonstração local e D06 para consolidação dos commits e encerramento da V1. Essas decisões não alteram nenhuma regra RB01-RB08. Dados fictícios, credenciais exclusivas, ausência de exposição pública da API/PostgreSQL e controles de rede/firewall são condições obrigatórias. Implantação pública não está autorizada.
