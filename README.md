# ITSM Incident Management API

![Identidade visual da ITSM Incident Management API](docs/assets/branding/banner.png)

**API REST para gerenciamento de incidentes de TI | Java 21 · Spring Boot 3.3.5 · PostgreSQL 16**

## Apresentação

Projeto de portfólio backend inspirado em processos de IT Service Management (ITSM). A API centraliza o ciclo de vida de incidentes, define responsabilidades de atendimento, acompanha prazos de SLA e registra alterações para consulta posterior.

O objetivo é demonstrar competências de engenharia de software além de um CRUD convencional: modelagem de regras de negócio, autorização contextual, consistência transacional, persistência relacional e validação automatizada.

| Validação histórica (10/12/2026) | Resultado |
|---|---|
| Suíte Maven completa | **55/55 testes aprovados**, sem falhas, erros ou ignorados |
| Smoke standalone | **35/35 requisições HTTP** com status esperado |

> **Estado da V1:** encerrada em 14/12/2026, aceita exclusivamente para desenvolvimento e demonstração local (D05/D06). Não é production-ready. Os resultados são registros históricos do agente implementador, não certificação independente. Consulte [segurança e limitações](#segurança-e-limitações).

## Funcionalidades

- Autenticação JWT, bloqueio de autenticação de usuários inativos e autorização contextual por quatro perfis.
- Abertura, consulta e atualização de incidentes, com transições de status controladas.
- Roteamento automático por categoria, atribuição de técnico e transferência de equipe conforme autorização.
- Cálculo de SLA por prioridade, indicação de proximidade do vencimento e consolidação histórica no fechamento.
- Histórico de alterações com autor, instante, ação e valores anteriores/novos, na mesma transação da operação de negócio.
- Controle otimista de concorrência para evitar sobrescrita silenciosa de alterações obsoletas.
- Pesquisa filtrada e paginada, respeitando a visibilidade do usuário.
- Bootstrap do primeiro administrador e cadastro/consulta administrativa de usuários, equipes e categorias.

## Tecnologias

| Responsabilidade | Tecnologias |
|---|---|
| Linguagem e build | Java 21, Maven |
| API e validação | Spring Boot 3.3.5, Spring MVC, Bean Validation |
| Segurança | Spring Security, JWT (JJWT), BCrypt |
| Persistência | PostgreSQL 16, Spring Data JPA, Hibernate, Flyway |
| Operação local e documentação | Docker Compose, Spring Boot Actuator, Springdoc OpenAPI / Swagger UI |
| Testes | JUnit 5, Mockito, MockMvc, H2, Testcontainers |

## Arquitetura

Monólito modular REST, com separação entre a interface HTTP, serviços de aplicação, políticas de domínio e persistência. A autenticação integra o fluxo HTTP; a autorização contextual é aplicada nas regras dos casos de uso.

| Pacote | Responsabilidade |
|---|---|
| `com.itsm.config` | Configurações transversais, tratamento de exceções, OpenAPI e relógio |
| `com.itsm.security` | Autenticação, JWT e identidade do usuário |
| `com.itsm.admin` | Provisionamento administrativo e bootstrap inicial |
| `com.itsm.incident.api` | Endpoints de incidentes |
| `com.itsm.incident.application` | Orquestração dos casos de uso e transações |
| `com.itsm.incident.domain` | Políticas de transição, visibilidade e SLA |
| `com.itsm.incident.dto` | Contratos de entrada, saída e paginação |
| `com.itsm.incident.persistence` | Entidades, repositórios e especificações de consulta |

A persistência utiliza migrações Flyway e controle otimista via `@Version`. O histórico é append-only nas operações normais: uma falha no registro de auditoria deve reverter a operação de negócio. O desenho lógico e as decisões arquiteturais estão em [ARCHITECTURE.md](docs/ARCHITECTURE.md).

**Diagramas técnicos:**

- [Arquitetura da aplicação](docs/diagrams/architecture.md)
- [Modelo entidade-relacionamento](docs/diagrams/database.md)
- [Ciclo de vida dos incidentes](docs/diagrams/incident-lifecycle.md)

## Regras de negócio

### Perfis e visibilidade

| Perfil | Visibilidade | Responsabilidades e restrições |
|---|---|---|
| `USER` | Próprios incidentes | Solicitante, sem operações gerenciais não autorizadas |
| `TECHNICIAN` | Incidentes de suas equipes | Atendimento e autoatribuição conforme as políticas |
| `MANAGER` | Todos os incidentes | Gestão de incidentes, incluindo transferência de equipe |
| `ADMIN` | Todos os incidentes | Gestão de incidentes e provisionamento administrativo |

Visibilidade não implica autorização para toda operação. Não existe autocadastro nem alteração do próprio perfil para elevar privilégios. A abertura define o solicitante pela identidade autenticada, status `OPEN`, prioridade `MEDIUM` e equipe da categoria ativa. A atribuição inicial é à equipe; o técnico é opcional, deve pertencer à equipe e não pode sobrescrever indevidamente uma atribuição existente. Uma transferência incompatível exige remoção ou substituição explícita do técnico, sem alteração parcial.

### Ciclo de vida

| Estado de origem | Destinos possíveis | Condição adicional |
|---|---|---|
| `OPEN` | `IN_TRIAGE` | Autorização |
| `IN_TRIAGE` | `IN_PROGRESS` | Autorização |
| `IN_PROGRESS` | `WAITING_FOR_USER`, `RESOLVED` | Solução obrigatória ao resolver |
| `WAITING_FOR_USER` | `IN_PROGRESS` | Autorização |
| `RESOLVED` | `CLOSED`, `IN_PROGRESS` | Justificativa obrigatória ao reabrir |
| `CLOSED` | Nenhum | Abrir novo incidente se necessário |

Todas as transições dependem de autorização. A API rejeita transições inválidas (409) e a ausência de solução ou justificativa obrigatória (400).

### SLA

| Prioridade | Prazo em horas corridas | Alerta nos últimos 20% |
|---|---:|---:|
| `CRITICAL` | 1 h | 12 min |
| `HIGH` | 4 h | 48 min |
| `MEDIUM` | 8 h | 96 min |
| `LOW` | 24 h | 288 min |

Os prazos incluem noites, fins de semana e feriados. A mudança de prioridade reinicia o prazo integral no instante da alteração. O vencimento não fecha o incidente.

No fechamento, o sistema registra `closed_at` e consolida `slaBreached`: fechar exatamente no vencimento cumpre o SLA; fechar depois representa violação. `slaNearDue` é sempre `false` para incidentes fechados. A passagem do tempo não altera o resultado histórico; incidentes não fechados usam o relógio atual. A migração Flyway V2 preenche o timestamp dos registros fechados existentes com o último evento de fechamento ou, na ausência dele, `updated_at`.

### Pesquisa e consistência

Filtros por status, prioridade, equipe, técnico e período de criação. A visibilidade é aplicada antes da paginação, com máximo de 100 itens por página e ordenação limitada aos campos permitidos. Não há meta numérica de desempenho aprovada.

Consulte as [regras consolidadas](docs/BUSINESS_RULES.md) e os [requisitos](docs/REQUIREMENTS.md) para os critérios de aceitação completos.

## Endpoints

Após iniciar a aplicação localmente:

| Recurso | Endereço |
|---|---|
| Swagger UI | `http://localhost:8080/swagger-ui/index.html` |
| OpenAPI | `http://localhost:8080/v3/api-docs` |
| Health | `http://localhost:8080/actuator/health` |

Autentique-se em `POST /api/v1/auth/login`. Use o `accessToken` retornado somente no cabeçalho `Authorization: Bearer <token>`. As tabelas resumem os contratos, não substituem o OpenAPI nem concedem permissões adicionais.

### Incidentes e autenticação

| Método | Rota | Descrição |
|---|---|---|
| `POST` | `/api/v1/auth/login` | Login e emissão de JWT |
| `POST` | `/api/v1/incidents` | Abertura com identidade autenticada, prioridade MEDIUM e equipe da categoria |
| `GET` | `/api/v1/incidents` | Pesquisa filtrada e paginada, limitada à visibilidade do perfil |
| `GET` | `/api/v1/incidents/{id}` | Consulta respeitando visibilidade |
| `PATCH` | `/api/v1/incidents/{id}` | Atualização de título/descrição |
| `POST` | `/api/v1/incidents/{id}/transitions` | Transição controlada de status |
| `PATCH` | `/api/v1/incidents/{id}/priority` | Mudança de prioridade e novo SLA integral |
| `PATCH` | `/api/v1/incidents/{id}/team` | Transferência de equipe |
| `PUT` / `DELETE` | `/api/v1/incidents/{id}/technician` | Atribuição ou remoção de técnico |
| `GET` | `/api/v1/incidents/{id}/history` | Histórico paginado e somente leitura |

### Provisionamento administrativo

O administrador inicial pode cadastrar e listar os recursos:

| Operação | Endpoint | Acesso |
|---|---|---|
| Listar usuários | `GET /api/v1/admin/users` | ADMIN |
| Cadastrar usuário | `POST /api/v1/admin/users` | ADMIN |
| Listar equipes | `GET /api/v1/admin/teams` | ADMIN |
| Cadastrar equipe | `POST /api/v1/admin/teams` | ADMIN |
| Listar categorias | `GET /api/v1/admin/categories` | ADMIN |
| Cadastrar categoria e associá-la a uma equipe ativa | `POST /api/v1/admin/categories` | ADMIN |
| Consultar categorias ativas para abertura de incidentes | `GET /api/v1/categories` | Qualquer usuário autenticado |

Exemplo de `POST /api/v1/admin/users`:

```json
{
  "username": "tecnico1",
  "email": "tecnico1@example.com",
  "displayName": "Técnico de suporte",
  "password": "<senha temporária com pelo menos 12 caracteres e até 72 bytes UTF-8>",
  "role": "TECHNICIAN",
  "teamIds": ["<UUID de uma equipe ativa>"]
}
```

O corpo de resposta não contém senha nem hash BCrypt. Técnicos precisam pertencer a pelo menos uma equipe ativa. A criação de usuários, equipes e categorias exige autorização ADMIN; não existe auto-cadastro nem endpoint para alterar o próprio perfil ou elevar privilégios. USER consulta somente seus incidentes; TECHNICIAN, os incidentes de suas equipes; MANAGER e ADMIN têm visibilidade gerencial. Apenas MANAGER e ADMIN podem alterar a equipe de um incidente.

As operações acima provisionam e consultam os registros. Conforme limitação de escopo V1 aprovada pelo proprietário em 10/12/2026, edição, desativação e remoção administrativas não são oferecidas; poderão ser avaliadas em eventual V2, ainda não aprovada. A autenticação de usuários inativos continua bloqueada e não é alterada por essa limitação.

### Contrato de erros HTTP

As respostas usam `timestamp`, `status`, `error`, `message` e `path`. A API diferencia:

- `400`: corpo, parâmetro ou campo obrigatório inválido, inclusive solução/justificativa ausente.
- `401`: login ou token ausente/inválido.
- `403`: usuário autenticado sem autorização.
- `404`: recurso inexistente ou incidente fora da visibilidade permitida.
- `409`: transição de estado inválida, conflito de dados únicos ou concorrência.
- `500`: erro inesperado com mensagem pública genérica, sem stack trace ou detalhes internos.

## Execução local

### Pré-requisitos

- Java 21 e Maven 3.9 ou superior.
- Docker Desktop/Engine com Docker Compose.
- Portas TCP 5432 (PostgreSQL) e 8080 (API) disponíveis.
- Ambiente dedicado, dados fictícios, credenciais exclusivas e controles de rede/firewall que impeçam a exposição pública de ambos os serviços.

**Atenção:** o Compose mantém `5432:5432` por D04; sem restrições adicionais de rede/firewall, o Docker pode publicar a porta em todas as interfaces do host. Nenhuma regra de firewall foi alterada. Execute apenas em rede confiável, limite conexões de entrada e pare o container quando não estiver em uso. Não exponha a API nem o PostgreSQL à Internet.

### Instalação limpa no Windows (PowerShell)

Abra PowerShell no diretório do projeto. O `.env` abaixo é local e ignorado pelo Git. Gere credenciais próprias; não use senhas compartilhadas ou valores de exemplo. Este procedimento é para uma instalação limpa: não sobrescreva um `.env` existente nem regenere a senha de um banco persistido sem planejamento. O exemplo grava o arquivo em ASCII; use dados fictícios e credenciais compatíveis com essa codificação.

```powershell
$pgBytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($pgBytes)
$postgresPassword = -join ($pgBytes | ForEach-Object { $_.ToString('x2') })

$jwtBytes = New-Object byte[] 32
[Security.Cryptography.RandomNumberGenerator]::Create().GetBytes($jwtBytes)
$jwtSecret = [Convert]::ToBase64String($jwtBytes)

$bootstrapUsername = Read-Host 'Nome de usuário do primeiro administrador'
$bootstrapEmail = Read-Host 'E-mail do primeiro administrador'
$bootstrapDisplayName = Read-Host 'Nome de exibição do primeiro administrador'
$securePassword = Read-Host 'Senha temporária do primeiro administrador (mínimo 12 caracteres, máximo 72 bytes UTF-8)' -AsSecureString
$passwordPointer = [Runtime.InteropServices.Marshal]::SecureStringToBSTR($securePassword)
try {
    $bootstrapPassword = [Runtime.InteropServices.Marshal]::PtrToStringBSTR($passwordPointer)
} finally {
    [Runtime.InteropServices.Marshal]::ZeroFreeBSTR($passwordPointer)
}

@(
    "POSTGRES_PASSWORD=$postgresPassword"
    "JWT_SECRET_BASE64=$jwtSecret"
    "ITSM_BOOTSTRAP_ADMIN_USERNAME=$bootstrapUsername"
    "ITSM_BOOTSTRAP_ADMIN_EMAIL=$bootstrapEmail"
    "ITSM_BOOTSTRAP_ADMIN_DISPLAY_NAME=$bootstrapDisplayName"
    "ITSM_BOOTSTRAP_ADMIN_PASSWORD=$bootstrapPassword"
) | Set-Content -LiteralPath '.env' -Encoding ascii

Remove-Variable pgBytes, jwtBytes, postgresPassword, jwtSecret, bootstrapPassword, securePassword
```

O arquivo de configuração do Compose lê `.env` automaticamente. O volume `itms_postgres_data` é declarado como volume nomeado gerenciado pelo Compose: será criado automaticamente numa instalação nova; se já existir com esse nome, será reutilizado. Não é necessário criar o volume manualmente. Não remova esse volume para reiniciar ou atualizar o ambiente.

Inicie o PostgreSQL e carregue as variáveis para o processo PowerShell/Maven sem imprimi-las:

```powershell
docker compose up -d postgres
Get-Content -LiteralPath '.env' | ForEach-Object {
    if ($_ -match '^([^=]+)=(.*)$') {
        [Environment]::SetEnvironmentVariable($matches[1], $matches[2], 'Process')
    }
}
$env:DB_PASSWORD = $env:POSTGRES_PASSWORD
mvn spring-boot:run
```

Na primeira inicialização de um banco sem usuários, Flyway aplica as migrations e, se o bootstrap estiver habilitado e corretamente configurado, a aplicação cria o primeiro `ADMIN` com BCrypt a partir das variáveis de bootstrap. A senha não é impressa em logs ou respostas. Depois de confirmar o primeiro login, remova `ITSM_BOOTSTRAP_ADMIN_*` do `.env` e do ambiente do processo; bancos que já contenham qualquer usuário não executam novamente o bootstrap. Com o bootstrap habilitado e a tabela de usuários vazia, a aplicação exige uma configuração válida do administrador inicial. Credenciais ausentes ou inválidas causam falha na inicialização do bootstrap. Não existe senha administrativa padrão. A senha deve possuir pelo menos 12 caracteres e não ultrapassar 72 bytes quando codificada em UTF-8.

Para manter o segredo inicial fora do `.env`, forneça diretamente as variáveis de bootstrap ao processo usando um secret manager. Não as coloque em arquivos versionados, scripts compartilhados ou na linha de comando.

### Variáveis de ambiente

| Variável | Finalidade / padrão |
|---|---|
| `DB_URL` | `jdbc:postgresql://localhost:5432/itsm` |
| `DB_USERNAME` | `itsm` |
| `DB_PASSWORD` | Senha do PostgreSQL utilizado; obrigatória |
| `POSTGRES_PASSWORD` | Senha do PostgreSQL do Compose; obrigatória |
| `JWT_SECRET_BASE64` | Chave aleatória Base64 de pelo menos 32 bytes |
| `JWT_EXPIRATION_SECONDS` | Validade do token em segundos; padrão `3600` |
| `ITSM_BOOTSTRAP_ADMIN_ENABLED` | `true` por padrão; `false` somente quando o bootstrap for deliberadamente desativado |
| `ITSM_BOOTSTRAP_ADMIN_USERNAME` | Nome de usuário do primeiro ADMIN |
| `ITSM_BOOTSTRAP_ADMIN_EMAIL` | E-mail do primeiro ADMIN |
| `ITSM_BOOTSTRAP_ADMIN_DISPLAY_NAME` | Nome de exibição do primeiro ADMIN |
| `ITSM_BOOTSTRAP_ADMIN_PASSWORD` | Mínimo 12 caracteres e máximo 72 bytes UTF-8 |

As quatro variáveis de identidade e senha de bootstrap são necessárias quando o banco está sem usuários e o bootstrap está habilitado. O Compose e a aplicação devem utilizar credenciais correspondentes.

### Proteção das credenciais locais

O arquivo `.env` contém credenciais locais em texto simples e deve permanecer privado, com acesso restrito ao usuário responsável pelo ambiente. O `.gitignore` não protege arquivos já rastreados nem impede seu compartilhamento manual.

Não compartilhe seu conteúdo em commits, issues, pull requests, capturas de tela, gravações ou relatórios de execução. Utilize exclusivamente credenciais geradas para este ambiente e dados fictícios; não reutilize senhas pessoais, corporativas ou chaves de outros projetos. Use um banco dedicado à demonstração, não o banco original de desenvolvimento nem uma base real ou compartilhada.

Após confirmar o provisionamento inicial, remova as variáveis de bootstrap conforme as instruções acima. Encerre a sessão de terminal utilizada para carregar as credenciais quando concluir a demonstração.

### Encerrar e reiniciar

- Encerre a API com `Ctrl+C`.
- Pare o PostgreSQL sem apagar dados: `docker compose stop postgres`.
- Reinicie: `docker compose up -d postgres`, carregue as variáveis de ambiente e execute `mvn spring-boot:run`.
- Não use `docker compose down -v` para encerrar o ambiente: essa opção remove volumes e dados persistidos.

## Testes e validação

A estratégia combina testes unitários de políticas de domínio, testes de integração HTTP com MockMvc e testes de persistência PostgreSQL. H2 é utilizado nos cenários automatizados apropriados; Testcontainers e a execução opt-in do Compose permitem verificar comportamentos com PostgreSQL. O SLA utiliza relógio controlável nos testes de fronteira.

### Executar os testes

```powershell
mvn test
```

Com Docker disponível, a suíte inclui os testes PostgreSQL com Testcontainers. Os seis testes adicionais contra o PostgreSQL do Compose são opt-in:

```powershell
$env:DB_PASSWORD = $env:POSTGRES_PASSWORD
$env:ITSM_RUN_LOCAL_POSTGRES_TESTS = 'true'
mvn test
Remove-Item Env:DB_PASSWORD -ErrorAction SilentlyContinue
Remove-Item Env:ITSM_RUN_LOCAL_POSTGRES_TESTS -ErrorAction SilentlyContinue
```

Se as variáveis estiverem somente no `.env`, carregue-as no processo PowerShell com o trecho de leitura apresentado na seção de instalação. Os testes locais do Compose usam dados identificados e limpam somente seus próprios registros. O relatório de validação registra comandos, resultados e limitações observadas em cada execução.

### Resultados históricos (CP-04, 10/12/2026)

| Validação registrada | Resultado |
|---|---|
| Suíte Maven completa | 55 aprovados, 0 falhas, 0 erros, 0 ignorados |
| Testcontainers | 7 testes aprovados |
| PostgreSQL Compose opt-in | 6 testes aprovados |
| Bootstrap PostgreSQL isolado | 2 testes aprovados |
| Build e inicialização standalone | JAR executável validado |
| Instalação limpa | Migrações Flyway V1/V2 e primeiro ADMIN confirmados |
| Health e OpenAPI | Disponibilidade confirmada |
| Smoke HTTP | 35/35 requisições com status esperado |
| Reinicialização | Persistência e autenticação confirmadas |

A suíte completa foi registrada com Docker disponível e os testes PostgreSQL Compose opt-in habilitados. Os subconjuntos de testes já integram o total de 55; o smoke HTTP é uma validação operacional separada. Os resultados não devem ser somados. Não houve nova execução de testes nesta revisão editorial.

Veja o [relatório consolidado de validação](docs/VALIDATION_REPORT.md) e o [relatório de runtime](docs/runtime-validation-report.md).

## Segurança e limitações

### Escopo e riscos residuais

A V1 foi encerrada em 14/12/2026 por D06, após o aceite condicional D05 dos riscos residuais exclusivamente para desenvolvimento e demonstração local. São condições obrigatórias: dados fictícios, credenciais exclusivas, preservação do registro de vulnerabilidades e controles de rede/firewall que impeçam a exposição pública da API e do PostgreSQL.

A disponibilização do código-fonte no GitHub, sujeita à autorização específica do proprietário, não equivale à implantação pública da aplicação. Não há autorização para implantação pública. O projeto não é production-ready; não há garantia de ausência de exploração ou remediação das vulnerabilidades. Antes de qualquer implantação pública é obrigatória a reavaliação integral dos riscos, com rede privada, regras de entrada restritivas, TLS para a API e proteção contra abuso na borda. A V1 não implementa rate limiting nem HTTPS; tais medidas não foram adicionadas ao seu escopo.

O scan de dependências de 10/12/2026 analisou 136 coordenadas e reportou 60 achados: 8 críticos, 32 altos, 15 médios e 5 baixos. Os 40 críticos/altos foram avaliados individualmente; os 20 médios/baixos não receberam avaliação individual. Os achados indeterminados permanecem indeterminados. D03 manteve as versões das dependências; D04 manteve a configuração do Compose, sem implicar aceite automático de riscos. D05 não representa remediação. Consulte a [revisão de segurança](docs/SECURITY-REVIEW.md) e o [registro de riscos](docs/SECURITY_RISK_REGISTER.md).

### Perfis de teste e limitações de segurança

Os valores de credenciais, usuários e endereços de e-mail presentes nas fixtures são destinados exclusivamente a cenários automatizados fictícios; não são credenciais operacionais e não devem ser reutilizados.

| Perfil | Finalidade | Demonstração local |
|---|---|---|
| Padrão | Execução com PostgreSQL e credenciais próprias | Permitida conforme D05 |
| `test` | Testes automatizados com H2 descartável | Não utilizar |
| `integration` | Testes de integração PostgreSQL | Não utilizar |

Os perfis `test` e `integration` utilizam uma chave JWT determinística destinada exclusivamente à execução reproduzível dos testes automatizados. Por decisão do proprietário (GH03-01, alternativa A, 14/12/2026), permanecem em `src/main/resources`, podendo integrar o JAR executável. A chave de teste deve ser considerada pública e não deve ser utilizada como credencial operacional nem reutilizada em outros ambientes.

Não execute esses perfis para demonstrações nem contra bancos de dados reais, compartilhados ou corporativos. Os testes PostgreSQL opt-in devem ser executados somente em uma instância local dedicada a desenvolvimento ou testes descartáveis. Para demonstrações locais, use a configuração padrão, um banco dedicado, credenciais próprias e dados fictícios.

O risco residual de ativação inadequada desses perfis é reconhecido e não foi tecnicamente remediado. O proprietário declarou que a chave foi utilizada exclusivamente para testes; essa declaração não constitui verificação independente dos ambientes anteriores. A preservação da configuração não modifica D05 nem autoriza implantação pública.

### Limites funcionais

A V1 não inclui frontend, microsserviços, mensageria, e-mail, integrações externas, multi-tenancy, BI ou operações administrativas de edição, desativação e remoção. CP-06 e eventual V2 não foram iniciados nem autorizados. A migração Flyway V2 não representa uma nova versão funcional do produto.

### Evidências e materiais de demonstração

Os resultados acima são registros históricos do agente implementador, não certificação independente de segurança ou prontidão para produção. Evidências externas brutas (logs, XML Surefire, saídas de ferramentas e matrizes de smoke) permanecem privadas até inspeção individual; compartilhe somente versões derivadas revisadas e sanitizadas.

Para capturas de tela, vídeos e demonstrações futuras, utilize ambiente dedicado e dados fictícios. Podem ser exibidos endpoints, diagramas, códigos HTTP, estados, resultados de testes e respostas sanitizadas. Não exponha tokens JWT completos, senhas, variáveis de ambiente, contas reais, caminhos pessoais, endereços privados específicos ou dados de terceiros. Revise também o conteúdo de terminal, Swagger, Postman e banco antes de compartilhar.

## Documentação técnica

Os documentos em `docs/` são as referências formais de consulta e desenvolvimento. Requisitos e regras não devem ser alterados sem autorização. Os relatórios distinguem resultados registrados, limitações e itens históricos.

| Documento | Conteúdo |
|---|---|
| [REQUIREMENTS.md](docs/REQUIREMENTS.md) | Requisitos e critérios de aceitação |
| [BUSINESS_RULES.md](docs/BUSINESS_RULES.md) | Regras de negócio e decisões aprovadas |
| [ARCHITECTURE.md](docs/ARCHITECTURE.md) | Arquitetura observada e decisões técnicas |
| [PROJECT_STATUS.md](docs/PROJECT_STATUS.md) | Estado oficial, decisões e checkpoints |
| [VALIDATION_REPORT.md](docs/VALIDATION_REPORT.md) | Resultados consolidados e limites das validações |
| [runtime-validation-report.md](docs/runtime-validation-report.md) | Histórico detalhado da validação operacional |
| [SECURITY-REVIEW.md](docs/SECURITY-REVIEW.md) | Revisão histórica de segurança |
| [SECURITY_RISK_REGISTER.md](docs/SECURITY_RISK_REGISTER.md) | Classificações técnicas e aceite administrativo dos riscos |
