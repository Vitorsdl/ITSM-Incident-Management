# Requisitos — ITSM Incident Management API V1

**Baseline:** CP-01 · 10/12/2026. Delimitação administrativa formalizada em CP-03 · 10/12/2026. Especificação consolidada; não certifica implementação. Fonte histórica: AI_HANDOFF.md (preservado no acervo privado de engenharia). IDs RF/RNF preservados.

## Objetivo e escopo
API REST de gestão de incidentes de TI para demonstrar competências Java Backend. Perfis USER, TECHNICIAN, MANAGER e ADMIN. Fora da V1: frontend, microsserviços, mensageria, e-mail, integrações externas, multi-tenancy e BI.

## Requisitos funcionais

| ID | Requisito | Critério de aceitação |
|---|---|---|
| RF01 | Autenticação JWT | Credenciais válidas de usuário ativo permitem autenticação; inválidas retornam 401. |
| RF02 | Autorização e visibilidade | USER vê próprios incidentes; TECHNICIAN vê os de suas equipes; MANAGER e ADMIN veem todos; acesso indevido é bloqueado no backend. |
| RF03 | Abertura | Categoria ativa determina equipe; solicitante autenticado, OPEN, MEDIUM e SLA de 8h são definidos pelo servidor. |
| RF04 | Consulta e atualização | Consultar e atualizar incidentes conforme autorização; entradas inválidas rejeitadas. |
| RF05 | Transições | Apenas transições de BUSINESS_RULES.md; solução obrigatória para resolução e justificativa para reabertura. |
| RF06 | Atribuição | No máximo um técnico da equipe; técnico pode assumir conforme política; transferência de equipe exclusiva de MANAGER/ADMIN. |
| RF07 | Prioridade e SLA | Prazos 1/4/8/24h; mudança de prioridade reinicia prazo integral; alerta em 20%; vencimento não encerra incidente. |
| RF08 | Auditoria | Alterações registram autor, instante, ação e antes/depois; falha de histórico reverte operação. |
| RF09 | Pesquisa | Filtros por status, prioridade, equipe, técnico e intervalo de criação; paginação e ordenação permitida respeitam visibilidade. |
| RF10 | Provisionamento | Instalação limpa permite criar o primeiro administrador com segurança e, após autenticação administrativa, cadastrar e consultar usuários, equipes e categorias. |

## Requisitos não funcionais

| ID | Requisito | Critério de aceitação |
|---|---|---|
| RNF01 | Arquitetura | Monólito modular Java 21/Spring Boot/Maven, sem serviços distribuídos. |
| RNF02 | Persistência | PostgreSQL, JPA/Hibernate e migrações Flyway; instalação limpa demonstrada. |
| RNF03 | Segurança | BCrypt, JWT, segredos externalizados, sem escalada de privilégios ou detalhes internos em respostas. |
| RNF04 | Consistência | Transações para negócio e auditoria; atualização concorrente obsoleta rejeitada com 409. |
| RNF05 | Eficiência de consulta | Paginação no banco, máximo 100 itens, ordenação por whitelist. Sem meta numérica de latência aprovada. |
| RNF06 | Testabilidade | JUnit 5, Mockito, integração, MockMvc e Testcontainers; relógio controlável. |
| RNF07 | Operação | Docker Compose, Actuator, README e OpenAPI/Swagger coerentes com execução real. |
| RNF08 | Contrato HTTP | 400 entrada inválida; 401 autenticação; 403 ação proibida; 404 inexistente/oculto; 409 conflito; 500 resposta segura. |

## Dependências e ordem de trabalho
Infraestrutura e provisionamento → autenticação/autorização → incidentes e roteamento → atribuição/transições/SLA → auditoria e pesquisa → testes e documentação. Esta é uma organização lógica, não uma ordem de reimplementação: já existe código.

## Aceite final
Ver PROJECT_STATUS.md e VALIDATION_REPORT.md. Pendências impeditivas devem ser resolvidas ou formalmente aceitas. O provisionamento administrativo REST de usuários, equipes e categorias está aprovado como RF10, limitado a cadastro e consulta protegidos por ADMIN.

### Delimitação administrativa aprovada para a V1

A V1 inclui bootstrap seguro do primeiro ADMIN e cadastro/consulta administrativa de usuários, equipes e categorias, com autenticação e autorização segundo as regras consolidadas. Não inclui edição, desativação ou remoção administrativa. Essas operações são uma limitação de escopo aceita, não uma pendência impeditiva; eventual inclusão poderá ser avaliada para uma V2 ainda não aprovada. O bloqueio da autenticação de usuários inativos e as proteções contra escalada de privilégios permanecem requisitos da V1, independentemente da limitação de escopo das operações administrativas.

Não há meta numérica de desempenho aprovada. A semântica de SLA pós-fechamento está formalmente aprovada conforme BUSINESS_RULES.md.

### Encerramento formal D05/D06

Em 14/12/2026, D05 aceitou os riscos residuais exclusivamente para desenvolvimento e demonstração local, com dados fictícios, credenciais exclusivas, nenhuma exposição pública da API/PostgreSQL e controles de rede/firewall obrigatórios. D06 autorizou a consolidação dos commits e o encerramento da V1 nesse escopo. O escopo funcional permanece congelado. Produção pública não está autorizada e reavaliação é obrigatória antes de qualquer implantação pública.
