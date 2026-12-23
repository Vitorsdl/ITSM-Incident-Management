# Relatório consolidado de validação — ITSM V1

**Validação técnica:** CP-04 · 10/12/2026.
**Última suíte completa registrada:** 10/12/2026.
**Encerramento formal da V1:** CP-05 · 14/12/2026, conforme D05/D06.
**Revisão editorial GH-02:** 14/12/2026 (sem nova execução de testes).

Os resultados de execução preservam suas datas originais. Revisões documentais posteriores não representam novas execuções de testes.

## Resumo executivo

### Validação automatizada

| Execução | Total de casos contabilizados | Aprovados | Falhas | Erros | Ignorados | Evidência |
|---|---:|---:|---:|---:|---:|---|
| 17/10/2026 — histórico | 45 | 38 | 0 | 0 | 7 | Resultado inicial informado; sete testes Testcontainers ignorados. |
| 18/10/2026 | 48 | 48 | 0 | 0 | 0 | Relatório histórico `runtime-validation-report.md`. |
| 20/10/2026 | 55 | 55 | 0 | 0 | 0 | Saída Maven salva; `BUILD SUCCESS`; Testcontainers e Compose opt-in executados. |
| 10/12/2026 — seleção focada anterior | 20 | 20 | 0 | 0 | 0 | Runner de testes, cinco arquivos diretamente relacionados a ajustes HTTP; não foi a suíte completa. |
| 10/12/2026 — suíte completa após CP-03 | 55 | 55 | 0 | 0 | 0 | `mvn test`, `BUILD SUCCESS`, exit code 0; inclui Testcontainers, PostgreSQL Compose opt-in e casos de SLA de igualdade. XML Surefire preservado separadamente. |
Os resultados de diferentes execuções são independentes e não devem ser somados. Os subconjuntos Testcontainers, PostgreSQL Compose opt-in e bootstrap já integram o total da suíte completa de 55 testes. As 35 requisições HTTP do smoke standalone constituem uma validação operacional separada e não representam testes adicionais da suíte Maven.

### Validação operacional — 10/12/2026

| Execução | Resultado | Evidência |
|---|---|---|
| Tentativa inicial pelo Debugger CP-04 | Bloqueada (histórico) | Sem processo/listener. Não foi a execução standalone final. |
| Build standalone CP-04 | PASS | `mvn clean package -DskipTests`: `BUILD SUCCESS`, exit 0; teste não executado por opção explícita. |
| Smoke standalone CP-04 | 35/35 requisições HTTP com status esperado | Matriz de requisições registrada na revalidação. |
| Reinício e persistência CP-04 | PASS | Persistência e login após restart comprovados no PostgreSQL isolado. |

## Suíte completa após aprovação CP-03 — 10/12/2026

Foi executado `mvn test` com Docker Desktop 29.8.1 disponível, `ITSM_RUN_LOCAL_POSTGRES_TESTS=true` e `DB_PASSWORD` lida do `.env` ignorado sem exibição. O output Maven mostrou **55 testes, 55 aprovados, 0 falhas, 0 erros, 0 ignorados; `BUILD SUCCESS`, exit code 0**.

| Suíte | Executados/aprovados | Falhas | Erros | Ignorados |
|---|---:|---:|---:|---:|
| `AdminManagementApiIntegrationTest` | 2/2 | 0 | 0 | 0 |
| `BootstrapAdminIntegrationTest` — PostgreSQL Testcontainers isolado | 2/2 | 0 | 0 | 0 |
| `ApiErrorContractIntegrationTest` | 7/7 | 0 | 0 | 0 |
| `IncidentLifecycleApiIntegrationTest` | 1/1 | 0 | 0 | 0 |
| `IncidentManagementApiIntegrationTest` | 1/1 | 0 | 0 | 0 |
| `IncidentSearchApiIntegrationTest` | 1/1 | 0 | 0 | 0 |
| `OpenApiContractIntegrationTest` | 1/1 | 0 | 0 | 0 |
| `IncidentApplicationServiceIntegrationTest` — Testcontainers | 7/7 | 0 | 0 | 0 |
| `IncidentApplicationServiceLocalPostgresTest` — Compose | 6/6 | 0 | 0 | 0 |
| `IncidentSlaClosureIntegrationTest` | 1/1 | 0 | 0 | 0 |
| `IncidentTransitionPolicyTest` | 3/3 | 0 | 0 | 0 |
| `IncidentVisibilityPolicyTest` | 4/4 | 0 | 0 | 0 |
| `SlaPolicyTest` | 7/7 | 0 | 0 | 0 |
| `IncidentRequestValidationTest` | 4/4 | 0 | 0 | 0 |
| `ItsmApplicationTests` | 1/1 | 0 | 0 | 0 |
| `JwtServiceTest` | 3/3 | 0 | 0 | 0 |
| `SecurityApiIntegrationTest` | 4/4 | 0 | 0 | 0 |
| **Total** | **55/55** | **0** | **0** | **0** |

Os 7 Testcontainers, 6 testes PostgreSQL Compose opt-in e 2 testes de bootstrap contra PostgreSQL isolado estão contabilizados no total. `SlaPolicyTest` (7/7) e `IncidentSlaClosureIntegrationTest` (1/1) passaram depois das novas asserções de fechamento exatamente no vencimento e de imutabilidade do resultado após 48 horas.

## Aprovações e critérios verificados

### Decisão CP-03 — SLA histórico

Proprietário aprovou em 10/12/2026: resultado `slaBreached` consolidado ao fechar; fechar exatamente no vencimento cumpre o prazo; fechar depois viola; incidentes fechados têm `slaNearDue=false`; passagem do tempo não altera resultado histórico. As regras restantes de SLA ficam inalteradas.

As asserções em `SlaPolicyTest.evaluatesSlaBreachAtTheHistoricalIncidentClosureTime` e `IncidentSlaClosureIntegrationTest.keepsSlaBreachStateAtClosureInsteadOfReevaluatingClosedIncidentsLater` cobrem fechamento antes, exatamente no vencimento, depois do vencimento e leitura posterior. Ambas as classes passaram na suíte 55/55 de 10/12.

### Decisão CP-03 — escopo administrativo

Bootstrap do primeiro ADMIN e cadastro/consulta de usuários, equipes e categorias são o escopo V1 aprovado. Edição, desativação e remoção foram aceitas fora de escopo e não são pendência impeditiva. A regra de bloqueio de autenticação para usuário inativo permanece.

## Histórico da falha Testcontainers

O relatório de 17/10 identificou sete testes ignorados por `@Testcontainers(disabledWithoutDocker = true)` e falha de descoberta no Windows envolvendo `npipe://\\.\pipe\docker_cli`/HTTP 400. Testcontainers passou de 1.20.3 para 1.21.4; a anotação deixou de converter falha de Docker em skips. Na execução registrada, Testcontainers detectou `npipe:////./pipe/docker_engine` sem `DOCKER_HOST`, e os sete casos passaram. Evidência detalhada em `runtime-validation-report.md`.

## Contratos e fluxos automatizados

| Fluxo/critério | Evidência | Resultado na suíte |
|---|---|---|
| Health / inicialização | `ItsmApplicationTests`, porta aleatória, HTTP 200 / `UP` | PASS |
| OpenAPI e esquema Bearer JWT | `OpenApiContractIntegrationTest` | PASS |
| 400 para corpo/campos/dados obrigatórios inválidos | `ApiErrorContractIntegrationTest`, `IncidentLifecycleApiIntegrationTest` | PASS |
| 401 para auth ausente/inválida e usuário inativo | `SecurityApiIntegrationTest`, `ApiErrorContractIntegrationTest` | PASS |
| 403 sem privilégio administrativo/gerencial | Testes de admin e incidentes; contrato OpenAPI | PASS |
| 404 recurso ausente/oculto | `ApiErrorContractIntegrationTest` e testes de visibilidade | PASS |
| 409 conflitos/transições; 500 sanitizado | Testes de contrato, lifecycle e admin | PASS |
| Criação, consulta, filtros, paginação, equipe, técnico, prioridade e histórico | MockMvc; PostgreSQL real para persistência/rollback/concorrência | PASS |
| Bootstrap em PostgreSQL isolado e rotas admin | `BootstrapAdminIntegrationTest`, `AdminManagementApiIntegrationTest` | PASS |
| SLA fechado, igualdade e imutabilidade | `SlaPolicyTest`, `IncidentSlaClosureIntegrationTest` | PASS |

## CP-04 — instalação isolada, inicialização e smoke — 10/12/2026

Portas 15432 e 18080 foram verificadas livres. Compose temporário usou projeto/container/volume exclusivos, bind PostgreSQL em `127.0.0.1:15432`, credenciais aleatórias temporárias e configuração Spring externa ao repositório. PostgreSQL ficou `healthy` e recebeu conexões na porta esperada. O volume original `itms_postgres_data` e o container original não foram utilizados.

A ferramenta Java Debug informou início de `com.itsm.ItsmApplication`, mas a verificação posterior encontrou **nenhuma sessão ativa**, nenhum processo Java correspondente e nenhum listener em 18080. A probe inicial `GET /actuator/health` recebeu conexão recusada, sem status HTTP. O arquivo de log configurado para a aplicação não foi criado. A consulta ao banco temporário mostrou zero tabelas públicas e ausência de `flyway_schema_history`; portanto migrations V1/V2 e bootstrap ADMIN não ocorreram. Logs locais da extensão Java têm mensagens de conflito de bundle OSGi (`org.objectweb.asm`), mas não contêm exceção da aplicação que comprove causa raiz. A causa do término não pôde ser determinada. Nenhum relançamento às cegas foi feito.

| Fluxo descoberto no código | Endpoint | Esperado | Recebido | Resultado |
|---|---|---:|---|---|
| Health | `GET /actuator/health` | 200 | Conexão recusada | Bloqueado |
| OpenAPI/bearer JWT | `GET /v3/api-docs` | 200 | Não enviado | Bloqueado |
| Login ADMIN e perfis | `POST /api/v1/auth/login` | 200 | Não enviado | Bloqueado |
| Cadastro de equipe/categoria/usuários | `POST /api/v1/admin/teams`, `/categories`, `/users` | 201 | Não enviado | Bloqueado |
| Criar incidente | `POST /api/v1/incidents` | 201 | Não enviado | Bloqueado |
| Consultar incidente próprio/de equipe | `GET /api/v1/incidents/{id}` | 200 | Não enviado | Bloqueado |
| Atribuir técnico | `PUT /api/v1/incidents/{id}/technician` | 200 | Não enviado | Bloqueado |
| Alterar prioridade por MANAGER | `PATCH /api/v1/incidents/{id}/priority` | 200 | Não enviado | Bloqueado |
| Transições válidas, resolução e fechamento | `POST /api/v1/incidents/{id}/transitions` | 200 | Não enviado | Bloqueado |
| Histórico | `GET /api/v1/incidents/{id}/history` | 200 | Não enviado | Bloqueado |
| Acesso sem JWT | `GET /api/v1/incidents` | 401 | Não enviado | Bloqueado |
| USER em operação gerencial | `PATCH /api/v1/incidents/{id}/priority` | 403 | Não enviado | Bloqueado |
| Transição inválida | `POST /api/v1/incidents/{id}/transitions` | 409 | Não enviado | Bloqueado |

As requisições restantes não foram tentadas após o primeiro sinal de indisponibilidade na tentativa histórica; ela não é a revalidação standalone descrita abaixo.

## CP-04 — revalidação standalone, smoke e persistência — 10/12/2026

Antes do comando `mvn clean`, os 17 XML Surefire da execução completa existente foram confirmados preservados fora de `target`: **55 testes, 0 falhas, 0 erros, 0 ignorados**. Isso é evidência da execução anterior; não foi repetida nesta etapa porque nenhuma alteração de produção ou dependência foi feita.

Ambiente: Windows 11, Java 21.0.12.1, Maven 3.10.0, Docker Desktop/Engine 29.8.1. A porta 5432 já era usada pelo PostgreSQL original saudável; 15432 e 18080 estavam livres. `.env` continha somente a chave `POSTGRES_PASSWORD`; não foram registrados valores. DB_URL, DB_USERNAME, DB_PASSWORD, JWT_SECRET_BASE64 e bootstrap foram fornecidos ao processo JAR por variáveis e arquivo temporário fora do repositório, com valores aleatórios não preservados nas evidências.

`mvn clean package -DskipTests` terminou com `BUILD SUCCESS`, exit code 0. Gerou o JAR Spring Boot executável `target/itsm-api-0.0.1-SNAPSHOT.jar` (60.358.589 bytes). O comando explicitamente não executou testes. O output Maven foi preservado como `mvn-clean-package-output.txt`.

A instância Compose temporária tinha projeto/container/volume exclusivos, banco `itsm`, credenciais temporárias e PostgreSQL publicado somente em `127.0.0.1:15432`. A porta/volume/container originais e o Compose versionado não foram usados ou alterados. A primeira invocação com `Start-Process` falhou antes do Spring: stderr registrou `Unable to access jarfile [caminho local truncado]` (mensagem sanitizada), porque o argumento do JAR não foi passado como um caminho citado com espaços. Após inspecionar esse stderr, a invocação foi corrigida uma vez. O JAR iniciou; a JVM JDK 21 foi identificada por PID na evidência privada, com novo processo confirmado no reinício e processo/listener ativos durante a validação. Exit code de processos terminados por erro/encerramento dirigido não ficou disponível; os logs sanitizados não apontaram falha de aplicação. A saída da inicialização e do restart foi guardada separadamente.

| Verificação standalone | Resultado observado |
|---|---|
| Health | `GET /actuator/health` → HTTP 200, `UP` |
| OpenAPI | `GET /v3/api-docs` → HTTP 200; título correto; esquema `bearerAuth` |
| Banco/migrações | `flyway_schema_history`: V1 e V2 com `success=true`; SQL executado no container temporário correto |
| Bootstrap | Banco novo: 1 ADMIN; nenhum valor de credencial/tokens foi gravado |
| Smoke autenticado | 35/35 requests com status esperado, matriz abaixo e arquivo externo `standalone-smoke-matrix.md` |
| Reinício | PostgreSQL e API reiniciados mantendo volume único; health UP e login ADMIN HTTP 200 |
| Persistência | Após restart: migrations `1:true,2:true`; 5 usuários, 1 ADMIN; incidente CLOSED/HIGH, `closed_at` presente e 8 eventos de histórico |

O smoke cobriu login ADMIN válido/inválido, 401 sem JWT, criação/listagem de equipe/categoria/usuários, login de USER/TECHNICIAN/MANAGER, criação e busca de incidente, leitura pelo solicitante/técnico/gestor, 404 para outro solicitante, 403 para prioridade/atribuição/admin sem permissão, atribuição autorizada, prioridade HIGH, transição inválida 409, sequência válida, solução obrigatória 400, resolução, fechamento, rejeição de reabertura de CLOSED (409), histórico e pesquisa. Respostas esperadas e recebidas estão registradas por método/endpoint na matriz sanitizada; nenhum bearer token/senha foi escrito nela.

Após preservar evidências sanitizadas, a JVM standalone, container/rede/volume Compose únicos e diretório temporário de credenciais/configuração/logs foram removidos. O volume `itms_postgres_data` e o container original `itsm-postgres` não foram alvo de comandos de cleanup; após a limpeza, o original estava `running/healthy`.

## Revisão de segurança CP-04 — 10/12/2026

Decisões do proprietário CP-04: **D03** manter versões e avaliar riscos; **D04** manter `5432:5432` no Compose. Nenhuma delas foi interpretada como aceite automático dos CVEs. Nenhuma versão, `pom.xml`, arquitetura, Compose ou firewall foi alterado. O registro individual de CVEs críticos/altos, escopo Maven, presença no JAR, precondições, aplicabilidade, patches oficiais e situação de aceite está em `SECURITY_RISK_REGISTER.md`.

### Dependências

Ferramenta: `appmod-validate-cves-for-java`, sobre 136 coordenadas resolvidas por `mvn -q dependency:list -DincludeScope=test` (compile/runtime/test, incluindo transitivas). Resultado: **60 advisories: 8 críticos, 32 altos, 15 médios e 5 baixos**. Nenhuma atualização foi aplicada. O resultado bruto com IDs, advisories e recomendações está preservado separadamente como `dependency-scan-raw.txt`; os arquivos Surefire de 10/12 também foram copiados para artefatos locais de sessão.

| Dependência resolvida | Recomendação da ferramenta | Achados | Prioridade/observação |
|---|---:|---:|---|
| `org.apache.tomcat.embed:tomcat-embed-core:10.1.31` | 10.1.58 | 36, incluindo os 8 críticos | Runtime embutido; tratar primeiro. CVEs críticos: CVE-2025-24813, CVE-2026-41293, CVE-2026-43515, CVE-2026-43512, CVE-2026-55276, CVE-2026-68525, CVE-2026-65182, CVE-2026-65905. |
| `com.fasterxml.jackson.core:jackson-databind:2.17.2` | 2.18.11 | 12 | Runtime JSON; inclui bypasses de validação polimórfica e DoS. |
| `com.fasterxml.jackson.core:jackson-core:2.17.2` | 2.18.11 | 4 | Runtime parser; inclui DoS em parser assíncrono/números. |
| `org.postgresql:postgresql:42.7.4` | 42.7.12 | 3 | Driver runtime; advisories de autenticação/SCRAM/DoS. |
| `org.springframework.boot:spring-boot:3.3.5` | 3.3.11 | 2 | Scanner sugere 3.3.11 para CVE-2025-22235 e CVE-2026-40973; para CVE-2026-40973, GHSA indica 3.3.19 como primeiro limite não afetado e a sugestão do scanner continua na faixa vulnerável. |
| `org.springframework.security:spring-security-crypto:6.3.4` | 6.3.8 | 1 | Componente de segurança runtime. |
| `net.minidev:json-smart:2.5.1` | 2.5.2 | 1 | Confirmar scope efetivamente empacotado antes de priorizar. |
| `org.assertj:assertj-core:3.25.3` | 3.27.7 | 1 | Dependência de teste; normalmente não integra o artefato runtime. |

Os alvos são recomendações do scanner, não upgrades verificados. Para CVE-2024-50379, a severidade HIGH reportada coexiste com CVSS v3 9.8 no advisory oficial. Atualizar o parent/BOM Spring Boot pode não levar Tomcat e Jackson a todos os alvos indicados; conferir o grafo resolvido e aplicar overrides mínimos quando necessário. Reexecutar a suíte completa e o scan após qualquer remediação aprovada. Não houve atualização indiscriminada.

### Revisão direcionada da aplicação e configuração

| Área | Evidência observada | Resultado |
|---|---|---|
| JWT/autenticação | `SecurityConfig`, `JwtService`, `JwtAuthenticationFilter`; API stateless, assinatura verificada e segredo mínimo de 256 bits | Cobertura automatizada anterior e login/negação no smoke standalone CP-04 aprovados |
| Usuário inativo | `DatabaseUserDetailsService` desabilita usuário inativo; `SecurityApiIntegrationTest.rejectsInvalidCredentialsAndInactiveUsers` | Teste automatizado aprovado; não houve fluxo de desativação administrativa no smoke, fora do escopo V1 |
| Perfil/objeto | `IncidentVisibilityPolicy` e filtros no serviço; testes de visibilidade e pesquisa cobrem USER/TECHNICIAN/MANAGER/ADMIN | Testes e smoke standalone CP-04 aprovados; matriz inclui visibilidade, 403 e 404 |
| Elevação de privilégio | Cadastro protegido por ADMIN; sem auto-cadastro/alteração de perfil pelo próprio usuário; bootstrap só em banco sem usuários | Inspeção, testes e bootstrap CP-04 em DB vazio favoráveis; smoke cobriu provisionamento e rejeições |
| Validação/erros | DTOs com Bean Validation e handler separado para 400/401/403/404/409/500; inesperados retornam mensagem genérica | Contrato automatizado anterior passou |
| Segredos/artefatos | `.env` ignorado pelo Git; credenciais efêmeras CP-04 não foram registradas em evidências e os arquivos temporários foram apagados | Verificado; pacote source-only final inspecionado e sem arquivos proibidos |
| Rede PostgreSQL | Compose versionado usa `5432:5432` sem bind explícito, potencialmente todas as interfaces | Recomendação histórica: `127.0.0.1:5432:5432` como alternativa de redução de exposição. D04 manteve `5432:5432`; D05 exige controles de rede/firewall que impeçam exposição pública. Compose e firewall não foram alterados |
| Implantação pública | Não foi identificada configuração de rate limiting nem HTTPS na API local | Limitação explícita; exigir TLS e rate limiting na borda antes de exposição pública |

Esta revisão foi direcionada e não é certificação independente. As evidências de startup e smoke sanitizadas ficam em `startup-and-smoke.md`, fora do pacote e do repositório.

Uma revisão independente confirmou a exposição potencial do PostgreSQL publicado sem bind de loopback e o risco de transporte HTTP sem TLS; ambos permanecem registrados sem alteração, conforme o escopo aprovado. Também confirmou os limites de criação/bootstrap de senhas BCrypt; não foi identificada evidência de hash legado vulnerável. Como a proveniência de contas anteriores do banco original não foi verificada e o comprimento original não pode ser inferido do hash, a aplicabilidade do CVE-2025-22228 a essas contas permanece indeterminada.

Em 14/12/2026, o proprietário aprovou D05 para aceitar os riscos residuais exclusivamente para desenvolvimento e demonstração local, com dados fictícios, credenciais exclusivas e nenhuma exposição pública da API/PostgreSQL. Controles de rede/firewall são obrigatórios. D05 não corrige vulnerabilidades, não confirma ausência de exploração e não certifica produção. Os achados indeterminados continuam indeterminados e os 20 médios/baixos não receberam avaliação individual. D06 autorizou a consolidação dos commits locais e o encerramento da V1 nesse escopo.

## Pendências/limitações restantes

| ID | Estado | Pendência |
|---|---|---|
| P01 | Concluído em revalidação posterior | JAR executou contra PostgreSQL Compose vazio isolado; Flyway V1/V2, bootstrap do ADMIN e health/OpenAPI foram comprovados. A tentativa inicial bloqueada permanece como histórico. |
| P02 | Compose configurado e validado | Volume novo gerenciado foi criado e PostgreSQL ficou saudável em projeto isolado; não repetir sobre o volume local. |
| P03 | Corrigido e testado | Nenhuma divergência conhecida na cobertura atual; manter contrato. |
| P04 | Decisão aprovada e teste executado | Limites e imutabilidade passaram na suíte completa. |
| P05 | Aceito condicionalmente por D05 | 60 advisories reportados (8 críticos, 32 altos, 15 médios, 5 baixos); nenhuma dependência corrigida. Riscos residuais aceitos apenas para desenvolvimento/demonstração local em 14/12/2026. 20 médios/baixos não avaliados individualmente; reavaliação obrigatória antes de produção pública. |
| P06 | Concluído em revalidação posterior | Smoke autenticado 35/35 e persistência após reinício da API/PostgreSQL temporários comprovados; recursos exclusivos removidos. |

Docker Desktop estava disponível. Aplicação é API JSON-only, sem UI HTML/SPA; Playwright/browser E2E não se aplica. Node estava disponível, mas não era dependência de validação deste produto.

O container Compose existente esteve saudável; consulta confirmou uma conta `admin`. O volume foi preservado, sem remoção/recriação. `.env` permaneceu ignorado e não foi impresso ou incluído nos documentos. A saída Maven reportou deliberadamente a classe de exceção no log esperado do teste 500 sanitizado; a resposta pública não expôs detalhes.

## Reprodução no Windows

Requisitos: Java 21, Maven 3.9+, Docker Desktop/Engine e variáveis `.env` conforme README. Não imprima segredos.

```powershell
docker compose up -d postgres
Get-Content -LiteralPath '.env' | ForEach-Object {
    if ($_ -match '^([^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
$env:DB_PASSWORD = $env:POSTGRES_PASSWORD
$env:ITSM_RUN_LOCAL_POSTGRES_TESTS = 'true'
mvn test
```

Testcontainers não deve converter falha de descoberta em skip. Os testes Compose locais são opt-in e usam dados identificados próprios. Não executar `docker compose down -v` no volume do usuário.

## Veredito

- **Aprovados:** 55 na suíte completa de 10/12; seleção focada anterior: 20/20.
- **Falhas/erros/ignorados:** 0/0/0 na suíte completa.
- **Infraestrutura limpa:** PostgreSQL Compose isolado iniciou com volume exclusivo novo e permaneceu saudável. Na revalidação standalone, a API iniciou a partir do JAR executável, aplicou as migrações Flyway V1/V2 e provisionou exatamente um ADMIN. Os recursos temporários foram removidos após a preservação das evidências; o ambiente original permaneceu preservado.
- **Smoke/reinício:** 35/35 requisições HTTP retornaram os status esperados. O reinício da API e do PostgreSQL isolados confirmou a persistência dos dados, das migrações, do administrador, do incidente e do histórico, além da autenticação após reinicialização.
- **Dependências:** o scan reportou 60 advisories, sendo 8 críticos, 32 altos, 15 médios e 5 baixos. D03 determinou a manutenção das versões existentes para avaliação. D05 aceitou condicionalmente os riscos residuais exclusivamente para desenvolvimento e demonstração local. Nenhuma vulnerabilidade foi remediada; os 20 achados médios/baixos não receberam avaliação individual. Os achados indeterminados permanecem indeterminados, e a reavaliação é obrigatória antes de qualquer implantação pública.
- **Artefatos:** suíte 55/55 de 10/12 tem 17 XML Surefire copiados para pasta de evidência local; scan bruto e resultados CP-04 sanitizados também foram preservados fora do repositório.
- **Distribuição:** pacote source-only CP-04 contém 100 arquivos e foi conferido sem `.env`, `.git`, `target`, `.github` ou `.vscode`; SHA-256 completo consta na entrega.
- **Conclusão:** V1 CLOSED — ACCEPTED FOR LOCAL DEVELOPMENT AND DEMONSTRATION. D05/D06 aprovadas em 14/12/2026. Build, instalação, migrations/bootstrap, smoke e persistência standalone estão comprovados. Os riscos residuais foram aceitos condicionalmente para uso local; vulnerabilidades não foram remediadas e produção pública não está autorizada.
