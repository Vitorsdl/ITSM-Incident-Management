# Estado do projeto — ITSM V1

**Checkpoint final · Atualizado em 14/12/2026**

**Estado:** todas as decisões D01-D06 estão formalizadas. D05 aceita os riscos residuais exclusivamente para desenvolvimento e demonstração local, com dados fictícios, credenciais exclusivas e nenhuma exposição pública da API ou PostgreSQL. D06 autoriza a consolidação e encerra a V1 nesse escopo. Nenhuma vulnerabilidade foi remediada e o projeto não é production-ready.

## Marcos

| Marco | Estado |
|---|---|
| Escopo e regras | Consolidados; conferir REQUIREMENTS.md e BUSINESS_RULES.md |
| Correções de V1 | Correções de contrato/SLA presentes na implementação e registradas na consolidação final |
| Suíte completa registrada em 20/10/2026 | 55 aprovados, 0 falhas, 0 erros, 0 ignorados; ver VALIDATION_REPORT.md |
| Seleção focada anterior em 10/12/2026 | 20 aprovados, 0 falhas |
| Suíte completa em 10/12/2026 | 55 aprovados, 0 falhas, 0 erros, 0 ignorados; inclui os novos asserts de igualdade SLA |
| PostgreSQL Compose vazio em 10/12/2026 | Volume exclusivo criado automaticamente; healthcheck `healthy`; aplicação e migrações validadas; volume original preservado |
| CP-04 build e inicialização standalone | `mvn clean package -DskipTests` passou; JAR `itsm-api-0.0.1-SNAPSHOT.jar` executado durante validação; PID JVM capturado e processo encerrado após a evidência |
| CP-04 Flyway/bootstrap | V1 e V2 aplicadas; exatamente um ADMIN provisionado em banco vazio |
| CP-04 smoke/persistência | 35 requisições HTTP com status esperado; reinício da API e PostgreSQL isolados preservou ADMIN/incidente/histórico e login |
| CP-04 análise de dependências | 136 coordenadas resolvidas; 60 advisories: 8 críticos, 32 altos, 15 médios, 5 baixos; nenhuma dependência atualizada |
| Testcontainers | 7 testes aprovados na execução completa de 20/10 |
| PostgreSQL Compose opt-in | 6 testes aprovados na execução completa de 20/10 |
| Decisões formais CP-03 | SLA histórico e escopo administrativo aprovados em 10/12/2026 |
| Decisões formais CP-04 | D03: manter dependências e avaliar; D04: preservar `5432:5432`; ambas aprovadas em 10/12/2026 |
| Revisão direcionada de controles | Concluída; não é certificação independente |
| Encerramento da V1 | Aprovado em 14/12/2026 para desenvolvimento/demonstração local conforme D05/D06 |

## Pendências rastreáveis

| ID | Estado | Situação observada e evidência | Próximo aceite |
|---|---|---|---|
| P01 | Concluído em CP-04 operacional | JAR executável iniciou contra PostgreSQL Compose vazio isolado; Flyway `1:true,2:true`, ADMIN único e health UP confirmados. A falha anterior do Debugger não foi causa de produção; nesta etapa, uma invocação direta inicial também falhou por argumento JAR não citado em caminho com espaços, corrigida após diagnóstico do stderr. | Evidência disponível em VALIDATION_REPORT.md e pasta de evidência local. |
| P02 | Concluído e persistência validada | Projeto temporário criou volume exclusivo e PostgreSQL saudável. API e PostgreSQL foram reiniciados mantendo o volume; migrações e dados permaneceram consistentes. Container/volume originais foram preservados e o original continuou saudável. | Recursos temporários removidos após preservar evidências. |
| P03 | Corrigido e testado | Entradas inválidas/solução/justificativa ausentes retornam 400; transições inválidas, duplicatas e conflitos retornam 409; erro inesperado retorna 500 sanitizado. Suíte completa 55/55 em 10/12 após os ajustes. | Nenhuma divergência conhecida na cobertura atual; manter contrato. |
| P04 | Concluído e validado | Proprietário aprovou consolidação em `closed_at`, igualdade com vencimento como cumprimento, atraso posterior como violação, `slaNearDue=false` e imutabilidade histórica. Testes unitário e de integração, inclusive fechamento exatamente no prazo, passaram na suíte completa 55/55 em 10/12. | Nenhuma pendência conhecida para o critério aprovado; preservar esses testes. |
| P05 | Concluído — aceite local D05 | Os 40 findings críticos/altos e os riscos operacionais foram avaliados individualmente em SECURITY_RISK_REGISTER.md. O proprietário aceitou condicionalmente os riscos residuais em 14/12/2026 para desenvolvimento/demonstração local. Os 20 achados médios/baixos não receberam avaliação individual; achados indeterminados permanecem conhecidos. | Reavaliar antes de implantação pública; nenhuma remediação foi aplicada. |
| P06 | Concluído em CP-04 operacional | Health/OpenAPI, login válido/inválido, provisionamento, perfis, acesso não autenticado/não autorizado, visibilidade própria/equipe/manager, atribuição, prioridade, transições válidas/inválidas, solução obrigatória e histórico; persistência e login após restart. 35/35 statuses esperados. | Nenhuma pendência de smoke desta execução; evidências sanitizadas preservadas fora do repositório. |

A ausência de edição, desativação ou remoção administrativa foi formalmente aceita como limitação da V1 e não bloqueia o aceite. Usuários inativos continuam sem poder autenticar. A instalação standalone, banco vazio, migrações, bootstrap, smoke e persistência foram demonstrados no PostgreSQL isolado. O container/volume local original permaneceram saudáveis e intactos.

## Limites e preservação

- Não apagar, recriar ou migrar manualmente `itms_postgres_data`; o container `itsm-postgres` estava saudável e a conta `admin` permaneceu presente após a execução registrada.
- `.env` local está ignorado pelo Git; não incluir segredos em relatórios ou entregas.
- O scan de dependências e os XML Surefire foram copiados para artefatos de sessão locais fora do repositório; nenhum arquivo de credenciais foi preservado ali.
- Os alertas de dependências não foram corrigidos automaticamente. A lista de patches recomendados e os CVE IDs estão no relatório de validação; qualquer atualização deve ser seletiva e seguida por suíte completa.
- PostgreSQL local Compose permanece publicado como `5432:5432` por decisão expressa D04; a exposição depende da configuração de rede/firewall. Não houve mudança de firewall. A V1 não fornece rate limiting nem HTTPS.
- Durante os checkpoints anteriores, foram registradas alterações locais não commitadas que deveriam ser preservadas. D06 autorizou a consolidação dos commits locais, sem descarte do histórico existente. O estado atual das branches, commits e worktree deve ser verificado diretamente no repositório Git original; a distribuição source-only não contém metadados Git.
- As rotas administrativas atuais permitem criar e listar usuários, equipes e categorias. Edição, desativação e remoção estão fora do escopo V1 aprovado.

## Próximas ações

1. Conservar D03/D04 sem remediar vulnerabilidades ou alterar Compose/firewall nesta consolidação.
2. Aplicar D05 apenas ao uso local/demonstração com dados fictícios, credenciais exclusivas e nenhuma exposição pública.
3. Reavaliar integralmente os riscos antes de qualquer implantação pública.
4. Não iniciar CP-05 novamente como desenvolvimento funcional nem implementar CP-06/V2.

## Checkpoints

| ID | Marco | Estado |
|---|---|---|
| CP-01 | Contexto anterior às correções finais | Histórico/documentação de origem |
| CP-02 | Correções e validação registrada | Implementação presente; 55/55 reportados em 20/10 |
| CP-03 | Aprovação formal das decisões de negócio | SLA histórico e escopo administrativo aprovados |
| CP-04 | Investigação operacional e riscos | Build, instalação, migrations/bootstrap, smoke e persistência comprovados; avaliação de CVEs registrada |
| CP-05 | Encerramento V1 | Concluído em 14/12/2026 como V1 CLOSED — ACCEPTED FOR LOCAL DEVELOPMENT AND DEMONSTRATION |
| CP-06 | Eventual V2 | Futuro, não aprovado |

## Gate de encerramento

- [x] P04 confirmada pelo proprietário; igualdade no vencimento e imutabilidade passaram na suíte completa 55/55 em 10/12.
- [x] Edição, desativação e remoção administrativas formalmente aceitas fora do escopo V1.
- [x] Suíte completa executada em 10/12 após os ajustes finais: 55/55.
- [x] Build e execução standalone contra PostgreSQL vazio isolado; Flyway V1/V2 e bootstrap confirmados.
- [x] Smoke autenticado 35/35 e persistência após reinício da API/PostgreSQL isolados.
- [x] Triagem individual dos riscos críticos/altos e revisão independente concluídas; Decisão 03 não equivale a aceite de CVEs.
- [x] Decisão 04 registrada; publicação `5432:5432` preservada sem alteração do firewall.
- [x] Demonstrar criação automática e health do PostgreSQL Compose em volume isolado; preservar o volume local.
- [x] Inicializar API/Flyway/bootstrap ADMIN nesse ambiente Compose vazio.
- [x] Executar smoke standalone autenticado.
- [x] Aceitar condicionalmente os riscos residuais conforme D05 para desenvolvimento/demonstração local.
- [x] Testar persistência após reinício da API e PostgreSQL isolados.
- [x] Registrar D04; a configuração `5432:5432` permanece inalterada; TLS/rate limiting continuam requisitos para implantação pública.
- [x] Gerar e inspecionar pacote source-only após a atualização documental final, sem `.env`, `.git`, `target` ou arquivos de editor; SHA-256 completo registrado na entrega.
- [x] Autorização para consolidação local em commits registrada em D06, com preservação obrigatória do histórico. A execução efetiva e o estado atual do Git devem ser verificados no repositório original.
- [x] Segredos locais preservados fora do Git e da documentação.

**Estado final autorizado:** V1 CLOSED — ACCEPTED FOR LOCAL DEVELOPMENT AND DEMONSTRATION. D05 aceita os riscos residuais condicionalmente; D06 autoriza a consolidação e o encerramento da V1. CP-05 não iniciou nova implementação. Produção pública não está autorizada.
