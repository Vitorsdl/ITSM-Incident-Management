# Relatório de validação de runtime

**Validação técnica**: 2026-12-10 (CP-04)
**Última suíte completa registrada**: 2026-12-10
**Encerramento formal**: 2026-12-14 (D05/D06, CP-05)
**Revisão editorial GH-02**: 2026-12-14 (sem nova execução de testes)
**Repositório**: diretório raiz local do projeto (caminho absoluto omitido)
**Base histórica**: relatório de 17/10/2026; evidências posteriores são datadas individualmente abaixo.

## Resultado executivo

| Área | Resultado | Evidência |
|---|---|---|
| Inicialização e health | PASS em integração e standalone | `ItsmApplicationTests` verificou `UP` em porta aleatória; o JAR da revalidação standalone também confirmou health UP. |
| Suíte Maven completa | PASS em 20/10 e 10/12 | Em 10/12, `mvn test` com Testcontainers e testes locais opt-in: 55 executados, 55 aprovados, 0 falhas, 0 erros, 0 ignorados, `BUILD SUCCESS`. Incluiu o novo limite de SLA fechado exatamente no vencimento. |
| Testcontainers + PostgreSQL 16 | PASS | Os 7 testes antes ignorados passaram com Testcontainers 1.21.4 e o pipe Windows padrão. |
| PostgreSQL do Docker Compose | PASS | Os 6 testes opt-in passaram; o container continuou `healthy`. |
| Instalação limpa | PASS | PostgreSQL isolado, volume novo, Flyway e bootstrap. |
| Smoke HTTP standalone | PASS — 35/35 | Revalidação autenticada com respostas esperadas. |
| Reinício e persistência | PASS | API e PostgreSQL reiniciados mantendo os dados. |
| Testes API multi-etapa | PASS | Testes MockMvc exercitam criação/leitura, login, transições, autorização, prioridade/SLA, equipe/técnico, histórico, filtros, paginação, respostas HTTP e bootstrap administrativo. |

**Nota histórica de smoke:** os probes ao vivo de 18/10 foram aprovados em escopo limitado. Em 20/10 não havia servidor standalone ativo na porta esperada. A tentativa inicial de 10/12 via Java Debugger não permaneceu ativa e não estabeleceu uma causa de falha da aplicação. Essas ocorrências são preservadas como histórico e foram sucedidas pela revalidação standalone documentada no relatório consolidado.

**Veredito consolidado:** a suíte Maven completa registrada em 10/12/2026 apresentou 55 testes aprovados, sem falhas, erros ou testes ignorados. A revalidação standalone posterior confirmou a execução do JAR, as migrações Flyway, o bootstrap administrativo, 35/35 requisições HTTP com status esperado e a persistência após reinicialização. Os resultados fundamentam o encerramento formal da V1 em 14/12/2026, condicionado às decisões D05/D06 e restrito ao desenvolvimento e à demonstração local.

## Diagnóstico e correção do Testcontainers

O relatório anterior identificou Testcontainers 1.20.3 e sete testes protegidos por `@Testcontainers(disabledWithoutDocker = true)`. Quando a descoberta Docker falhava, o JUnit os marcava como ignorados, deixando o build com aparência de sucesso.

### Evidência antes da correção

- Docker Desktop 29.8.1 estava ativo, contexto `desktop-linux`, endpoint `npipe:////./pipe/dockerDesktopLinuxEngine`; `docker info` funcionou.
- A chamada explícita do Docker CLI aos pipes `npipe:////./pipe/docker_engine` e `npipe:////./pipe/dockerDesktopLinuxEngine` funcionou. `npipe:////./pipe/docker_cli` não era um endpoint utilizável.
- Com Testcontainers 1.20.3, a execução de diagnóstico dos sete testes ainda recebeu HTTP 400 e uma resposta que indicava `com.docker.desktop.address=npipe://\\.\pipe\docker_cli`. Definir `DOCKER_HOST=npipe:////./pipe/docker_engine` **não** corrigiu essa versão.
- Os sete métodos então ignorados eram:
  - `opensIncidentWithCategoryTeamAndSystemCalculatedInitialValues`
  - `assignsTechnicianAndRecordsPermittedStatusTransitions`
  - `hidesAnotherRequestersIncident`
  - `rollsBackIncidentWhenRequiredHistoryWriteFails`
  - `requiresExplicitTechnicianRemovalWhenTransferringTeams`
  - `recalculatesPriorityAndSlaTogether`
  - `rejectsStaleConcurrentIncidentUpdates`
- O mecanismo era a condição `disabledWithoutDocker = true` da extensão JUnit Testcontainers: ao não encontrar Docker, ela convertia a indisponibilidade em skips. A anotação foi alterada para `@Testcontainers`, sem remover testes nem alterar asserções, de modo que falhas de descoberta agora falham visivelmente.

### Correção e validação

- `pom.xml`: Testcontainers atualizado de 1.20.3 para **1.21.4**. A árvore de dependências confirmou `docker-java-api` e `docker-java-transport-zerodep` **3.4.2** (antes, 3.4.0).
- A release 1.21.4 declara compatibilidade com mudanças recentes do Docker Engine: [release oficial 1.21.4](https://github.com/testcontainers/testcontainers-java/releases/tag/1.21.4).
- Sem `DOCKER_HOST`, Testcontainers 1.21.4 encontrou `local Npipe socket (npipe:////./pipe/docker_engine)` e executou os sete casos; 7 aprovados, 0 falhas, 0 skips.
- Compatibilidade comprovada na configuração real deste Windows/Docker Desktop: não foi inferida apenas da versão nem presumida a partir de uma variável de ambiente.

## Resultado detalhado dos testes

Comando final:

```powershell
Get-Content -LiteralPath '.env' | ForEach-Object {
    if ($_ -match '^([^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
$env:DB_PASSWORD = $env:POSTGRES_PASSWORD
$env:ITSM_RUN_LOCAL_POSTGRES_TESTS = 'true'
mvn test
```

O valor de `.env` foi carregado somente para o processo de teste e não foi exibido. O comando terminou com **exit code 0 / BUILD SUCCESS**.

| Suíte | Executados | Aprovados | Falhas/erros | Ignorados |
|---|---:|---:|---:|---:|
| `ApiErrorContractIntegrationTest` | 7 | 7 | 0 | 0 |
| `AdminManagementApiIntegrationTest` | 2 | 2 | 0 | 0 |
| `BootstrapAdminIntegrationTest` (PostgreSQL isolado) | 2 | 2 | 0 | 0 |
| `IncidentSlaClosureIntegrationTest` | 1 | 1 | 0 | 0 |
| `IncidentLifecycleApiIntegrationTest` | 1 | 1 | 0 | 0 |
| `IncidentManagementApiIntegrationTest` | 1 | 1 | 0 | 0 |
| `IncidentSearchApiIntegrationTest` | 1 | 1 | 0 | 0 |
| `OpenApiContractIntegrationTest` | 1 | 1 | 0 | 0 |
| `IncidentApplicationServiceIntegrationTest` (Testcontainers) | 7 | 7 | 0 | 0 |
| `IncidentApplicationServiceLocalPostgresTest` (Compose) | 6 | 6 | 0 | 0 |
| `IncidentTransitionPolicyTest` | 3 | 3 | 0 | 0 |
| `IncidentVisibilityPolicyTest` | 4 | 4 | 0 | 0 |
| `SlaPolicyTest` | 7 | 7 | 0 | 0 |
| `IncidentRequestValidationTest` | 4 | 4 | 0 | 0 |
| `ItsmApplicationTests` | 1 | 1 | 0 | 0 |
| `JwtServiceTest` | 3 | 3 | 0 | 0 |
| `SecurityApiIntegrationTest` | 4 | 4 | 0 | 0 |
| **Total** | **55** | **55** | **0** | **0** |

**Não executados na suíte final**: nenhum. Os seis testes PostgreSQL do Compose são opt-in e foram habilitados nesta execução. Os sete testes Testcontainers foram executados, não ignorados.

### Tentativas intermediárias corrigidas

- Antes da atualização, a execução com Testcontainers 1.20.3 terminou com exit code 0 porque `disabledWithoutDocker` ignorou os sete testes; ela não é considerada uma validação aprovada.
- O primeiro compile dos novos testes HTTP encontrou uso de um método inexistente no `JsonNode`; o código do teste foi corrigido.
- A primeira execução funcional do teste de gestão encontrou uma expectativa de seis eventos enquanto o fluxo produzia oito eventos auditáveis. A expectativa foi corrigida para oito; a suíte final completa passou.

### Validação focada anterior — 10/12/2026

Após o ajuste final do contrato de conflito HTTP para mudança de prioridade em incidente fechado e tratamento genérico de violações de integridade, o runner de testes foi executado nos arquivos `AdminManagementApiIntegrationTest`, `ApiErrorContractIntegrationTest`, `IncidentManagementApiIntegrationTest`, `IncidentTransitionPolicyTest` e `SlaPolicyTest`: **20 aprovados, 0 falhas**. Essa validação focada cobre as alterações recentes, mas não substitui nem deve ser apresentada como uma nova execução da suíte completa de 55 testes. Naquele momento, a suíte completa ainda não havia sido repetida. A execução completa posterior está registrada na seção seguinte.

### Suíte completa após as decisões CP-03 — 10/12/2026

Após aprovação do SLA histórico e inclusão das asserções de fechamento exatamente no prazo, foi executado novamente `mvn test` com `ITSM_RUN_LOCAL_POSTGRES_TESTS=true` e `DB_PASSWORD` carregada do `.env` ignorado sem exibição. Docker Desktop 29.8.1 estava disponível. Resultado Maven: **55 testes, 55 aprovados, 0 falhas, 0 erros, 0 ignorados; `BUILD SUCCESS`, exit code 0**. Os 7 testes Testcontainers, 6 testes PostgreSQL Compose opt-in e 2 testes de bootstrap PostgreSQL isolado foram incluídos nesse total. `SlaPolicyTest` (7/7) e `IncidentSlaClosureIntegrationTest` (1/1) passaram incluindo o instante exato do vencimento e a imutabilidade do estado após 48 horas.

## Histórico de smoke e fluxos HTTP

Os resultados e limitações desta seção descrevem as execuções anteriores à revalidação standalone final de 10/12/2026. A tentativa inicial malsucedida permanece registrada como evidência histórica. Os resultados posteriores de inicialização, smoke autenticado e persistência estão consolidados em `VALIDATION_REPORT.md` e no bloco de veredito ao final deste documento.

Os probes ao vivo abaixo foram registrados em 18/10, não alteraram dados e passaram naquela execução. Em 20/10, uma nova tentativa de `GET /actuator/health` em `localhost:8080` falhou com conexão recusada; a suíte completa já havia terminado e não havia aplicação standalone ativa. Não houve tentativa de reinicialização. Os fluxos automatizados foram executados novamente na suíte final:

| Fluxo | Resultado | Evidência |
|---|---|---|
| `GET /actuator/health` | PASS em 18/10; indisponível em 20/10 | Evidência de inicialização naquela etapa: `ItsmApplicationTests` iniciou em porta aleatória e confirmou `UP`; o probe standalone de 20/10 não conectou. |
| `GET /v3/api-docs` e esquema de autenticação | PASS — HTTP Bearer, formato JWT | Verificação do documento OpenAPI e `OpenApiContractIntegrationTest`. |
| Login inválido | PASS em 18/10 e na suíte | Credenciais fictícias; `SecurityApiIntegrationTest`/`ApiErrorContractIntegrationTest` verificam 401, sem uso de conta local. |
| Incidentes sem JWT | PASS em 18/10 e na suíte | `GET /api/v1/incidents`; teste de segurança confirma 401. |
| Login válido e token | PASS | `SecurityApiIntegrationTest` e `IncidentLifecycleApiIntegrationTest`, com usuários isolados de teste. |
| Criação, consulta e campos obrigatórios | PASS | Testes MockMvc; confirmam identidade autenticada, estado `OPEN`, prioridade `MEDIUM` e equipe categorizada. |
| Transições válidas/inválidas | PASS | Testes MockMvc percorrem triagem, progresso, resolução, fechamento e reabertura. Transições ilegais retornam 409; solução ou justificativa obrigatória ausente retorna 400. |
| Regras por perfil | PASS | USER recebe 403 nas operações gerenciais; MANAGER e ADMIN conseguem a rota de equipe; visibilidade de USER/TECHNICIAN/MANAGER é testada por API. |
| Pesquisa, filtros e paginação | PASS | Teste MockMvc verifica status/prioridade/equipe, escopo de visibilidade, ordenação e página. |
| Prioridade, SLA, equipe e atribuição | PASS | Teste MockMvc verifica novo prazo HIGH de quatro horas, troca de equipe, elegibilidade do técnico e proteção contra transferência inconsistente. |
| Histórico e integridade | PASS | Histórico é consultado pela API; testes PostgreSQL verificam persistência, rollback e concorrência. |
| Prioridade após fechamento | PASS | O fluxo de gestão fecha o incidente e verifica que a mudança de prioridade retorna 409; `IncidentSlaClosureIntegrationTest` comprova que o resultado histórico do SLA não muda após o fechamento. |

O smoke HTTP ao vivo de 18/10 **não** executou login válido nem operações de escrita contra o banco local: elas são cobertas pelos testes MockMvc com dados descartáveis e pelos testes PostgreSQL. Em 10/12, o debugger informou sessão iniciada com perfil de teste e porta 18080, mas a probe recebeu conexão recusada e `getDebugSessionInfo` informou que não havia sessão ativa. Seguindo a regra de não relançar após a primeira falha sem causa corrigida, não houve retry. Essa limitação da tentativa inicial não foi falha da suíte automatizada e foi superada pela revalidação standalone posterior. Não foram usadas credenciais locais em probes.

## Auditoria das regras de negócio V1

| Regra | Implementação verificada | Teste correspondente | Resultado |
|---|---|---|---|
| 1. Prioridade inicial `MEDIUM` | `IncidentApplicationService.openIncident` | `IncidentApplicationServiceIntegrationTest.opensIncidentWithCategoryTeamAndSystemCalculatedInitialValues`; `IncidentLifecycleApiIntegrationTest` | PASS |
| 2. Equipe inicial pela categoria | `IncidentApplicationService.openIncident` usa a equipe ativa da categoria | Teste Testcontainers de abertura; `IncidentLifecycleApiIntegrationTest` confirma `responsibleTeamId` | PASS |
| 3. SLA corrido: CRITICAL 1h, HIGH 4h, MEDIUM 8h, LOW 24h | `IncidentPriority.slaDuration`; `SlaPolicy.start` | `SlaPolicyTest.computesSlaDurationForEveryPriority`; `startsSlaUsingTheConfiguredPriorityDuration` | PASS |
| 4. Alerta com 20% ou menos do prazo vigente | `SlaPolicy.isNearDue` compara tempo restante ao prazo integral da prioridade | `SlaPolicyTest.alertsAtTwentyPercentRemainingButNotJustBeforeThreshold` | PASS |
| 5. Troca de prioridade inicia SLA integral no instante da mudança | `SlaPolicy.changePriority`; `IncidentApplicationService.changePriority` persiste início e prazo e registra eventos | `SlaPolicyTest.changingPriorityStartsAFullNewSlaFromTheChangeInstant`; teste Testcontainers de prioridade; `IncidentManagementApiIntegrationTest` | PASS |
| 6. Só gestor/administrador alteram equipe | `IncidentVisibilityPolicy.canChangeResponsibleTeam`; verificação no serviço | `IncidentVisibilityPolicyTest.managersAndAdminsCanViewAllIncidentsAndOnlyTheyCanTransferTeams`; `IncidentManagementApiIntegrationTest` (USER 403, MANAGER/ADMIN permitidos) | PASS |
| 7. USER vê próprios; TECHNICIAN vê equipes; MANAGER/ADMIN veem todos | `IncidentVisibilityPolicy` e `IncidentSpecifications.search` | `IncidentVisibilityPolicyTest`; `IncidentSearchApiIntegrationTest`; filtros/visibilidade PostgreSQL | PASS |
| 8. Transições de status controladas | `IncidentTransitionPolicy.validate` | `IncidentTransitionPolicyTest`; `IncidentLifecycleApiIntegrationTest` via HTTP | PASS |
| 9. Histórico registra operações relevantes e é transacional | `IncidentApplicationService.appendHistory`; entidades/repositório de histórico | Testes Testcontainers e Compose para histórico e rollback; testes API de lifecycle/gestão | PASS |
| 10. Concorrência não sobrescreve silenciosamente | `Incident.@Version`; conflitos tratados por `ApiExceptionHandler` | `IncidentApplicationServiceIntegrationTest.rejectsStaleConcurrentIncidentUpdates`; `IncidentApplicationServiceLocalPostgresTest.rejectsConcurrentStaleWriteInPostgres` | PASS na persistência; conflito concorrente exercitado diretamente no serviço/banco |
| 11. Senhas/segredos não expostos | `AuthService` retorna `LoginResponse` sem `passwordHash`; `JwtService` exige chave externa Base64 >=256 bits; BCrypt em `SecurityConfig` | `SecurityApiIntegrationTest` cobre autenticação; inspeção do DTO/serviços confirma os campos publicados | PASS na implementação; sem teste dedicado de serialização que procure explicitamente `passwordHash` |
| 12. Erros de API consistentes | `ApiExceptionHandler` e handlers de segurança | 7 testes em `ApiErrorContractIntegrationTest`; `OpenApiContractIntegrationTest` valida esquema; gestão verifica 409 para alteração após fechamento | PASS |
| 13. Bootstrap seguro do primeiro administrador | `BootstrapAdminService` cria ADMIN via variáveis de ambiente somente quando users está vazio, com BCrypt e lock PostgreSQL | `BootstrapAdminIntegrationTest` (2 testes com PostgreSQL isolado); `AdminManagementApiIntegrationTest` valida autorização/cadastro | PASS |
| 14. SLA histórico ao fechar | `Incident.closedAt`, migração Flyway V2 e cálculo de resposta baseado no instante do fechamento | `IncidentSlaClosureIntegrationTest` | PASS |
| 15. Fechamento exatamente no prazo cumpre SLA | Comparação estrita entre `closedAt` e `slaDueAt` | `SlaPolicyTest.evaluatesSlaBreachAtTheHistoricalIncidentClosureTime`; `IncidentSlaClosureIntegrationTest.keepsSlaBreachStateAtClosureInsteadOfReevaluatingClosedIncidentsLater` | PASS em 10/12/2026 |

## Alterações realizadas

- [pom.xml](../pom.xml): atualização do Testcontainers 1.20.3 para 1.21.4.
- [IncidentApplicationServiceIntegrationTest.java](../src/test/java/com/itsm/incident/application/IncidentApplicationServiceIntegrationTest.java): remoção de `disabledWithoutDocker`, tornando falhas de descoberta visíveis.
- [IncidentApplicationServiceLocalPostgresTest.java](../src/test/java/com/itsm/incident/application/IncidentApplicationServiceLocalPostgresTest.java): dados de teste com identificadores únicos; limpeza limitada aos registros próprios; teste de rollback compara a contagem anterior em vez de exigir banco vazio. Isso evita apagar usuários ou incidentes preexistentes no Compose.
- Novos testes API: [IncidentLifecycleApiIntegrationTest.java](../src/test/java/com/itsm/api/IncidentLifecycleApiIntegrationTest.java), [IncidentManagementApiIntegrationTest.java](../src/test/java/com/itsm/api/IncidentManagementApiIntegrationTest.java) e [IncidentSearchApiIntegrationTest.java](../src/test/java/com/itsm/api/IncidentSearchApiIntegrationTest.java).
- Bootstrap e administração: `src/main/java/com/itsm/admin/**`, configurações de bootstrap e proteção de rotas; testes `BootstrapAdminIntegrationTest` e `AdminManagementApiIntegrationTest`.
- Semântica HTTP/SLA: handler de exceções, exceções de validação/conflito, instante de fechamento, migração V2 e testes de contrato/ciclo de vida/SLA.
- [docker-compose.yml](../docker-compose.yml): volume nomeado gerenciado pelo Compose, sem pré-requisito de volume externo.
- [README.md](../README.md): instruções Windows para instalação limpa, variáveis, bootstrap, administração, testes, OpenAPI e operação.

Nenhuma funcionalidade de produção foi reescrita.

## Comandos e reprodução no Windows

### Suíte completa com Testcontainers

Com Docker Desktop ativo:

```powershell
mvn test
```

Testcontainers 1.21.4 usa o pipe padrão; não é necessário definir `DOCKER_HOST` nesta configuração confirmada.

### Suíte completa incluindo o PostgreSQL existente do Compose

```powershell
docker compose up -d postgres
$passwordLine = Get-Content .env | Where-Object { $_.StartsWith('POSTGRES_PASSWORD=') } | Select-Object -First 1
if (-not $passwordLine) { throw 'POSTGRES_PASSWORD não encontrado no .env ignorado pelo Git' }
$env:DB_PASSWORD = $passwordLine.Substring('POSTGRES_PASSWORD='.Length)
$env:ITSM_RUN_LOCAL_POSTGRES_TESTS = 'true'
mvn test
Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
Remove-Item Env:ITSM_RUN_LOCAL_POSTGRES_TESTS -ErrorAction SilentlyContinue
Remove-Variable passwordLine -ErrorAction SilentlyContinue
```

Não imprima `$passwordLine` ou `$env:DB_PASSWORD`. Para verificar o serviço sem mostrar configuração:

```powershell
docker compose ps
docker info --format 'Docker server={{.ServerVersion}} OS={{.OperatingSystem}}'
```

### Smoke HTTP seguro

```powershell
$base = 'http://localhost:8080'
Invoke-RestMethod "$base/actuator/health"
$openapi = Invoke-RestMethod "$base/v3/api-docs"
$openapi.components.securitySchemes.bearerAuth
```

Os testes automatizados verificam os status 401 de login inválido e acesso sem JWT, sem usar senha local.

## Integridade local e limitações das execuções anteriores

- `itsm-postgres` permaneceu `running/healthy`; a linha de usuário `admin` continuou presente (consulta de contagem retornou 1 após a suíte). Nenhum volume foi removido, recriado ou migrado manualmente.
- O Compose avisou que o volume nomeado existente `itms_postgres_data` está associado ao projeto legado `itms`, embora a configuração atual use o projeto `itsm`. O volume foi explicitamente preservado e reutilizado; em uma instalação nova, o volume nomeado é criado pelo Compose sem `external: true`.
- O bootstrap também foi executado nos testes contra PostgreSQL isolado sem dados, cobrindo migrações e criação do primeiro ADMIN sem tocar no volume local existente. A execução do Compose atual não foi convertida em teste de instalação limpa para evitar apagar/substituir dados do usuário.
- Em 10/12, um projeto Compose separado criou um volume nomeado vazio; PostgreSQL ficou `healthy` e `select current_database()` retornou `itsm`. Uma primeira tentativa isolada foi interrompida porque o mapeamento herdado da porta 5432 já estava ocupado; os recursos exclusivamente criados por ela foram removidos. A repetição sem portas publicadas passou, e container, volume e rede temporários foram limpos. O volume e o container locais não foram tocados. Essa verificação inicial não iniciou a API nesse novo banco, portanto não comprovou Flyway/bootstrap via Compose; a revalidação standalone posterior comprovou ambos em outro ambiente isolado.
- `.env` permaneceu ignorado pelo Git e não foi exibido nem copiado para arquivos versionados. O comando de teste removeu `DB_PASSWORD` e a variável opt-in antes de terminar; as demais variáveis carregadas existiram somente no processo PowerShell temporário, que foi encerrado.
- O teste local PostgreSQL foi ajustado antes da execução para não executar mais `deleteAll()` sobre as tabelas compartilhadas.
- Nenhum teste relevante ficou ignorado ou sem execução na execução final.
- Limite histórico (superado pela revalidação standalone): o smoke ao vivo de 18/10 cobriu health, docs, login inválido e acesso sem JWT; a repetição em 20/10 não conectou. Os fluxos de escrita/com usuário válido foram validados por testes MockMvc e PostgreSQL, sem mutações no banco da aplicação local.
- A tentativa anterior de iniciar uma instância adicional na porta `18080` retornou sessão de debug inicialmente, mas a checagem posterior não encontrou sessão ou listener nessa porta. Naquela tentativa não houve retry nem encerramento de processo; na verificação final daquela tentativa também não havia servidor em `8080`. A revalidação standalone posterior é registrada no bloco de veredito.

## CP-04 — tentativa operacional inicial e revisão de segurança (10/12/2026)

A tentativa operacional descrita a seguir antecede a revalidação standalone final; seus limites não representam o estado final da V1.

Portas 15432 e 18080 estavam livres antes da execução. Foi criado um Compose temporário com nomes exclusivos de projeto, container e volume, PostgreSQL limitado a `127.0.0.1:15432`, credenciais aleatórias temporárias e configuração Spring fora do repositório. O PostgreSQL ficou saudável; o volume original `itms_postgres_data` não foi usado.

A ferramenta Java Debug retornou “Debug session started”, porém `getDebugSessionInfo` informou que não havia sessão ativa. A inspeção encontrou nenhum processo Java correspondente e nenhum listener em 18080. `GET /actuator/health` recebeu conexão recusada, sem status HTTP. O arquivo de log da aplicação não foi criado; o banco temporário permaneceu com zero tabelas públicas, sem `flyway_schema_history` nem `users`. Não houve aplicação de V1/V2 ou bootstrap ADMIN. Os logs da extensão Java foram inspecionados: mostraram conflito OSGi de bundle `org.objectweb.asm`, mas não uma exceção do app que estabeleça a causa da saída. A causa raiz permanece **indeterminada**; não houve relançamento sem diagnóstico. Outros endpoints não foram enviados. Reinício/persistência ITSM não pôde ser exercitado.

Todos os recursos exclusivos (container, volume e rede) foram removidos; os arquivos temporários com credenciais foram apagados. Após limpeza, o container original `itsm-postgres` estava `running/healthy` e `itms_postgres_data` permaneceu presente. Evidência sanitizada e matriz endpoint/status foram preservadas fora do repositório em `startup-and-smoke.md`.

### CVE scan

Em 10/12/2026, `appmod-validate-cves-for-java` analisou 136 coordenadas resolvidas em compile/runtime/test, incluindo transitivas, e reportou **60 advisories: 8 críticos, 32 altos, 15 médios e 5 baixos**. Nenhuma dependência foi atualizada. O resultado bruto está preservado como `dependency-scan-raw.txt`; os 17 XML Surefire da suíte de 10/12 foram copiados para a mesma pasta de evidência local.

Maiores grupos identificados e targets indicados pela ferramenta:

- Tomcat embutido `10.1.31` → `10.1.58`: 36 CVEs, incluindo 8 críticos.
- Jackson Databind/Core `2.17.2` → `2.18.11`: 12 + 4 CVEs.
- PostgreSQL JDBC `42.7.4` → `42.7.12`: 3 CVEs.
- Spring Boot `3.3.5` → `3.3.11`: 2 CVEs (uma sem patch disponível segundo a ferramenta).
- Spring Security Crypto `6.3.4` → `6.3.8`: 1; json-smart `2.5.1` → `2.5.2`: 1; AssertJ `3.25.3` → `3.27.7`: 1.

Os alvos não foram aplicados nem testados. Confirmar escopo runtime de cada dependência e a compatibilidade do BOM antes de fazer patches mínimos; repetir scan e suíte completa após qualquer atualização aprovada.

### Controles observados e limites

- JWT stateless, verificação de assinatura/expiração, chave mínima de 256 bits; usuários inativos são carregados como disabled.
- `SecurityConfig` protege `/api/v1/admin/**` com role ADMIN; as políticas de incidente aplicam visibilidade por solicitante/equipe e os serviços restringem mudanças gerenciais.
- DTOs usam Bean Validation; erros inesperados retornam mensagem genérica e logam apenas tipo da exceção. Testes automatizados anteriores exercitam autenticação, autorização, visibilidade e contrato 400/401/403/404/409/500.
- `.env` local está ignorado pelo Git; credenciais efêmeras CP-04 não foram guardadas no relatório e seus arquivos foram removidos.
- Compose versionado publica PostgreSQL em `5432:5432` sem bind explícito de loopback. A recomendação de bind em loopback (`127.0.0.1:5432:5432`) foi registrada como alternativa técnica de redução de exposição. D04 manteve expressamente o mapeamento versionado `5432:5432`. D05 condiciona o uso local à existência de controles de rede/firewall que impeçam a exposição pública. Nenhuma alteração no Compose ou firewall foi realizada.
- A API local não fornece rate limiting nem HTTPS. TLS e rate limiting na borda são necessários antes de publicação; fora do escopo atual V1.
- Revisão é direcionada, não certificação independente. Os advisories críticos/altos não foram remediados. D05 aceita condicionalmente os riscos residuais para uso local em 14/12/2026; implantação pública não está autorizada.

## Bloco de veredito

```text
environment:
  docker: AVAILABLE — Docker Desktop 29.8.1; engine info funcional
  node: AVAILABLE — v25.8.1
  playwright: N/A — API REST sem interface HTML; Playwright não aplicável
  infra-tier: PRIMARY(Docker-based) — Testcontainers e Compose PostgreSQL executados
  browser-tier: SKIPPED — não há interface web renderizada
startup: PASS — build standalone `mvn clean package -DskipTests` e execução direta do JAR comprovados; uma primeira chamada falhou por quoting do caminho com espaços, causa confirmada no stderr e corrigida antes de nova execução; health UP
integration: PASS — exit_code: 0; passed: 55, failed: 0, skipped: 0; H2, Testcontainers/PostgreSQL 16, PostgreSQL isolado para bootstrap e PostgreSQL Compose
clean-compose-postgres: PASS — volume novo isolado e PostgreSQL healthy; API aplicou Flyway V1/V2, fez bootstrap de um ADMIN, iniciou health/OpenAPI, smoke autenticado e restart/persistência passaram; recursos temporários exclusivos limpos
e2e: PASS — 35 requests HTTP standalone autenticados/negativos com códigos esperados; matriz sanitizada CP-04 em evidência local; browser não aplicável a API sem UI
security-scan: FINDINGS — 136 coordenadas; 60 advisories: 8 critical, 32 high, 15 medium, 5 low; no upgrades applied
cp04-startup-smoke: PASS — direct standalone JAR on isolated database; migrations, bootstrap, OpenAPI, 35 HTTP results, restart, and data persistence verified
security-risk-review: TRIAGE_COMPLETE — 40 critical/high findings individually assessed and independently reviewed; D05 conditionally accepts residual risks for local development/demonstration only
overall: CLOSED_ACCEPTED_LOCAL — V1 accepted for local development/demonstration under D05/D06; public deployment remains unauthorized
```
