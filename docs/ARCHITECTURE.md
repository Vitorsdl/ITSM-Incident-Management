# Arquitetura — ITSM V1

**Validação técnica:** CP-04 · 10/12/2026.
**Encerramento formal:** CP-05 · 14/12/2026 (D05/D06).
**Revisão editorial GH-02:** 14/12/2026 (sem nova validação).

Estrutura conferida no código atual do repositório. Resultados de execução e limites de validação constam em VALIDATION_REPORT.md.

## Estilo e stack
Monólito modular REST, Java 21, Spring Boot, Maven, PostgreSQL, JPA/Hibernate, Flyway, Spring Security, JWT, BCrypt, Bean Validation, Springdoc OpenAPI, Actuator e Docker Compose. Testes com JUnit 5, Mockito, MockMvc, H2 e Testcontainers/PostgreSQL.

## Visão lógica
```mermaid
flowchart TD
  C[Cliente HTTP] --> S[Spring Security / JWT]
  S --> A[Controllers REST]
  A --> U[Serviços de aplicação]
  U --> D[Políticas de domínio]
  U --> R[Repositórios JPA]
  R --> P[(PostgreSQL)]
  U --> H[Histórico transacional]
  H --> R
  F[Flyway] --> P
```
Diagrama conceitual, não topologia de implantação verificada.

## Estrutura observada no código
| Pacote | Responsabilidade / exemplos |
|---|---|
| com.itsm.config | SecurityConfig, ApiExceptionHandler, OpenApiConfig, TimeConfig |
| com.itsm.security | AuthController, AuthService, CurrentActorProvider, DatabaseUserDetailsService, JWT |
| com.itsm.admin | Camadas api, application, bootstrap e dto para provisionamento administrativo e bootstrap inicial do ADMIN |
| com.itsm.incident.api | IncidentController |
| com.itsm.incident.application | IncidentApplicationService, IncidentUseCases, exceções de aplicação |
| com.itsm.incident.domain | IncidentTransitionPolicy, IncidentVisibilityPolicy, SlaPolicy, enums |
| com.itsm.incident.dto | Contratos de entrada, saída e paginação |
| com.itsm.incident.persistence | Entidades, repositórios e especificações de consulta |

## API observada
Base `/api/v1/incidents`:
| Método | Sufixo | Operação |
|---|---|---|
| POST | / | Abrir |
| GET | / | Pesquisar |
| GET | /{incidentId} | Consultar |
| PATCH | /{incidentId} | Atualizar |
| POST | /{incidentId}/transitions | Transição |
| PATCH | /{incidentId}/priority | Prioridade |
| PATCH | /{incidentId}/team | Equipe |
| PUT | /{incidentId}/technician | Atribuir |
| DELETE | /{incidentId}/technician | Remover atribuição |
| GET | /{incidentId}/history | Histórico |

Autenticação: `POST /api/v1/auth/login`. Operação/documentação: `/actuator/health`, `/v3/api-docs`. A tabela não substitui OpenAPI nem define permissões adicionais.

Provisionamento implementado: `GET/POST /api/v1/admin/users`, `GET/POST /api/v1/admin/teams`, `GET/POST /api/v1/admin/categories`, protegidos por ADMIN; `GET /api/v1/categories` lista categorias ativas para usuários autenticados. Não há nesta V1 endpoints administrativos de edição, desativação ou remoção desses recursos.

## Persistência e consistência
Entidades observadas: Incident, IncidentCategory, IncidentHistoryEvent, IncidentUser, Team. Categoria direciona equipe; incidente referencia solicitante, equipe e técnico opcional; histórico vinculado ao incidente. Controle otimista via @Version identificado anteriormente. Histórico e alteração de negócio devem compartilhar transação. Não inventar cardinalidades físicas ou colunas não verificadas; migrações Flyway são referência do esquema real.

## Decisões arquiteturais
| ID | Decisão | Motivação |
|---|---|---|
| ADR01 | Monólito modular | Escopo V1 e menor complexidade operacional |
| ADR02 | PostgreSQL + Flyway | Persistência relacional e migrações reproduzíveis |
| ADR03 | JWT + BCrypt | Autenticação e proteção de credenciais |
| ADR04 | Políticas de domínio e relógio controlável | Regras testáveis, inclusive temporais |
| ADR05 | Auditoria transacional e controle otimista | Consistência e rastreabilidade |
| ADR06 | Docker Compose e testes PostgreSQL | Execução local e validação de persistência real |
| ADR07 | Bootstrap ADMIN via ambiente apenas em banco sem usuários; rotas de provisionamento ADMIN-only | Inicialização sem credenciais padrão e sem auto cadastro |
| ADR08 | Volume nomeado Compose gerenciado, mantendo nome legado | Volume criado automaticamente em instalação nova sem perder o volume existente |
| ADR09 | Para incidentes fechados, `slaBreached` usa o instante de fechamento; igualdade com o vencimento cumpre o SLA; `slaNearDue=false` | Decisão aprovada pelo proprietário em CP-03 (10/12/2026); manter o resultado histórico imutável |
| ADR10 | V1 limita gestão administrativa a bootstrap e cadastro/consulta de usuários, equipes e categorias | Edição, desativação e remoção aceitas fora de escopo da V1; possível avaliação em V2 |

Motivações acima são sínteses documentais, não atas originais de decisão.

### Decisões do proprietário — CP-04 (10/12/2026)

- **Decisão 03:** manter as versões atuais de dependências e avaliar os riscos. Isto não aceita automaticamente nenhum advisory; achados e estado de aceitação constam em [SECURITY_RISK_REGISTER.md](SECURITY_RISK_REGISTER.md).
- **Decisão 04:** manter a publicação PostgreSQL `5432:5432` no Compose versionado. A decisão não altera o arquivo nem a rede do host; o Docker/firewall pode permitir acesso por outras interfaces. O risco de exposição é documentado separadamente e não se presume aceito além do escopo expresso da decisão.
- **Decisão 05 — 14/12/2026:** aceitar os riscos residuais exclusivamente para desenvolvimento e demonstração local, com dados fictícios, credenciais exclusivas, nenhuma exposição pública da API/PostgreSQL e controles de rede/firewall obrigatórios. Os achados indeterminados permanecem indeterminados e os 20 médios/baixos não foram avaliados individualmente. D05 não corrige vulnerabilidades, não confirma ausência de exploração e exige reavaliação antes de implantação pública.
- **Decisão 06 — 14/12/2026:** autorizar a consolidação dos commits locais e o encerramento da V1 após documentação das condições D05. Nenhuma mudança de arquitetura ou produção é autorizada por D06.

## Implantação e segurança
Aplicação e PostgreSQL em ambiente local conforme README/Compose. Segredos por ambiente; nunca publicar `.env`. O Compose declara volume nomeado `itms_postgres_data` sem `external: true`: novas instalações podem criá-lo automaticamente, e o nome existente é preservado/reutilizado.

Em CP-04, o artefato executável foi gerado com `mvn clean package -DskipTests` e iniciado diretamente com Java contra PostgreSQL temporário isolado. O banco, com volume exclusivo, estava limitado a `127.0.0.1:15432`; a API ouviu na porta 18080. Flyway aplicou V1/V2, bootstrap criou um ADMIN, health/OpenAPI responderam e o smoke autenticado foi concluído. Após reiniciar o serviço e o PostgreSQL sem remover o volume, o ADMIN continuou único e incidente/histórico persistiram. O volume/container originais permaneceram intocados e saudáveis. Evidências sanitizadas estão na pasta local de sessão registrada em VALIDATION_REPORT.md.

O Compose versionado conserva `5432:5432` por decisão expressa do proprietário, sem endereço de bind. Dependendo das regras de rede e firewall, isso pode permitir conexões por outras interfaces do host. Nenhuma regra do firewall foi alterada e o container original não foi recriado. Para uso local, restrinja conexões de entrada por controles administrados pelo ambiente, utilize uma rede confiável e não exponha PostgreSQL à Internet. Implantação pública requer rede privada/filtrada, TLS e proteção contra abuso na borda. A API V1 não implementa rate limiting nem TLS.

O bootstrap cria o primeiro ADMIN somente quando `users` está vazio, usando variáveis de ambiente e BCrypt; um lock transacional PostgreSQL serializa inicializações concorrentes. Testes com PostgreSQL isolado cobrem a criação em banco vazio e a não criação quando há qualquer usuário. Rotas de cadastro/consulta exigem ADMIN. Edição, desativação e remoção administrativas são limitações de escopo aceitas da V1 e não bloqueiam seu aceite. Usuários inativos continuam sem poder autenticar.

O resultado `slaBreached` de incidente fechado é consolidado em `closed_at`; exatamente no prazo significa cumprimento (`false`), após o prazo significa violação (`true`), e `slaNearDue` é sempre `false` para CLOSED. A decisão foi aprovada em CP-03 em 10/12/2026. Os testes unitário e de integração dos limites passaram na suíte completa dessa data; ver VALIDATION_REPORT.md.

Em 10/12/2026, a ferramenta `appmod-validate-cves-for-java` analisou 136 coordenadas Maven resolvidas e reportou 60 achados: 8 críticos, 32 altos, 15 médios e 5 baixos. Versões não foram alteradas. Os 40 achados críticos/altos foram individualmente avaliados contra os escopos Maven, JAR executável e advisories de fonte oficial no registro de riscos; a avaliação técnica dos achados e a decisão D03 não implicaram aceite automático dos riscos. Posteriormente, D05 formalizou a aceitação condicional dos riscos residuais exclusivamente para desenvolvimento e demonstração local, sem alterar a classificação técnica dos achados, remediar vulnerabilidades ou autorizar implantação pública. A revisão foi direcionada e não constitui certificação independente de segurança.

## Limites
Sem frontend, microsserviços, mensageria, integrações externas, multi-tenancy ou BI. Esta revisão operacional e de dependências não representa certificação independente. Uma tentativa CP-04 anterior via Java Debugger não deixou processo ativo e não teve causa estabelecida; na validação posterior, a primeira invocação direta falhou porque o argumento do JAR com espaços não estava corretamente citado. Após corrigir a chamada, o JAR iniciou; nenhum defeito de produção foi identificado. A suíte completa 55/55 de 10/12 permanece evidência anterior; o build standalone desta etapa usou `-DskipTests`, sem alterações de produção.
