# ITSM V1 — CP-04 Security Review Summary

**Assessment date:** 2026-12-10
**D05 acceptance and V1 closing (D06):** 2026-12-14
**GH-02 editorial revision:** 2026-12-14 (no new assessment or test run).
**Status:** Findings triaged; residual risks formally accepted only for local development/demonstration under D05.
**Scope:** Dependency advisories and targeted application/network review. This is not a penetration test or independent certification.

## Executive summary

The dependency scan resolved 136 Maven coordinates and reported 60 advisories: 8 critical, 32 high, 15 medium, and 5 low. All 40 critical/high findings were individually assessed against the resolved Maven scope, executable JAR contents, the advisory's preconditions, current application configuration, and the reported fixed version. Their complete per-advisory assessment and source links are in [`SECURITY_RISK_REGISTER.md`](SECURITY_RISK_REGISTER.md).

No dependency, production code, `pom.xml`, Compose configuration, or firewall rule was changed during CP-04. D03 preserves dependency versions for assessment. D04 preserves the PostgreSQL port mapping. D05, approved by the project owner on 2026-12-14, conditionally accepts the residual risks only for local development and demonstration.

## D05 formal residual-risk acceptance

| Field | Record |
|---|---|
| Decision | D05 - Residual risks |
| Decision date | 2026-12-14 |
| Approver | Project owner |
| Authorized scope | Local development and demonstration |
| Required conditions | Fictional data only; exclusive credentials; no public API exposure; no public PostgreSQL exposure; network and firewall controls retained; vulnerability register preserved |
| Risks covered | Assessed critical/high findings, known residual network/TLS/rate-limit risks, indeterminate findings, and medium/low findings not individually evaluated |
| Technical limitation | No vulnerabilities were remedied; indeterminate findings remain indeterminate; 20 medium/low findings were not individually evaluated |
| Administrative meaning | Conditional residual-risk acceptance, not remediation, exploit-absence confirmation, or production certification |
| Reassessment | Mandatory before any public deployment |

The D05 date is 14/12/2026. Public deployment remains unauthorized. The existing PostgreSQL `5432:5432` mapping remains under D04 and is acceptable only behind the required network and firewall controls.

## Critical findings (8)

| CVE | Component / assessed condition |
|---|---|
| CVE-2025-24813 | Tomcat 10.1.31; write-enabled Default Servlet, partial PUT, and case-insensitive filesystem are required; not enabled in the observed app. |
| CVE-2026-41293 | Tomcat 10.1.31; HTTP/2 header validation; HTTP/2 was not enabled in the observed configuration. |
| CVE-2026-43515 | Tomcat 10.1.31; overlapping container security constraints; none were configured in the app. |
| CVE-2026-43512 | Tomcat 10.1.31; requires Tomcat DIGEST authentication, which the app does not use. |
| CVE-2026-55276 | Tomcat 10.1.31; trigger remains indeterminate from the advisory summary. |
| CVE-2026-68525 | Tomcat 10.1.31; FORM authentication path; app uses stateless JWT and does not configure FORM login. |
| CVE-2026-65182 | Tomcat 10.1.31; authorization trigger remains indeterminate from the advisory summary. |
| CVE-2026-65905 | Tomcat 10.1.31; DIGEST replay-window condition; DIGEST is not configured. |

## High findings (32)

| CVE | Component / assessed condition |
|---|---|
| CVE-2026-68494 | Jackson Core 2.17.2; non-blocking parser path not configured. |
| CVE-2026-89407 | Jackson Core 2.17.2; numeric parsing DoS; runtime parser exposure is conditional. |
| CVE-2026-89425 | Jackson Core 2.17.2; affected `UTF8DataInputJsonParser` path not found. |
| CVE-2026-54512 | Jackson Databind 2.17.2; polymorphic typing/validator path not found. |
| CVE-2026-54513 | Jackson Databind 2.17.2; permissive array subtype validator not found. |
| CVE-2026-68497 | Jackson Databind 2.17.2; affected `Duration`/`XMLGregorianCalendar` input types not found in API DTOs. |
| CVE-2026-91776 | Jackson Databind 2.17.2; polymorphic deserialization path not found. |
| CVE-2026-91777 | Jackson Databind 2.17.2; reference/identity path not found in API DTOs. |
| CVE-2024-57699 | json-smart 2.5.1; test scope only and absent from the executable JAR. |
| CVE-2024-50379 | Tomcat 10.1.31; write-enabled Default Servlet and case-insensitive filesystem condition not configured; advisory severity label conflicts with CVSS v3 9.8. |
| CVE-2024-56337 | Tomcat 10.1.31; related file-handling condition not configured in the observed app. |
| CVE-2025-48988 | Tomcat 10.1.31; multipart upload path not present in current endpoints. |
| CVE-2025-52520 | Tomcat 10.1.31; size-limit bypass trigger not fully established; applicability remains indeterminate. |
| CVE-2025-53506 | Tomcat 10.1.31; requires HTTP/2, not enabled in the observed configuration. |
| CVE-2025-48989 | Tomcat 10.1.31; exact resource-release trigger remains indeterminate. |
| CVE-2025-55752 | Tomcat 10.1.31; path-traversal trigger remains indeterminate for the current routes. |
| CVE-2026-24734 | Tomcat 10.1.31; exact improper-input-validation trigger remains indeterminate. |
| CVE-2026-24880 | Tomcat 10.1.31; request-smuggling applicability depends on the request/proxy path. |
| CVE-2026-34487 | Tomcat 10.1.31; log-insertion trigger remains indeterminate; Access Log Valve not configured. |
| CVE-2026-34483 | Tomcat 10.1.31; affected `JsonAccessLogValve` not configured. |
| CVE-2026-42498 | Tomcat 10.1.31; WebSocket authentication path not present. |
| CVE-2026-43513 | Tomcat 10.1.31; `LockOutRealm` not configured; app uses Spring Security/JWT. |
| CVE-2026-41284 | Tomcat 10.1.31; WebDAV endpoints not configured. |
| CVE-2026-53404 | Tomcat 10.1.31; RewriteValve not configured. |
| CVE-2026-55957 | Tomcat 10.1.31; authentication trigger remains indeterminate. |
| CVE-2026-24400 | AssertJ 3.25.3; test scope only and absent from the executable JAR. |
| CVE-2025-49146 | PostgreSQL JDBC 42.7.4; `channelBinding=require` was not used in the validated connection. |
| CVE-2026-42198 | PostgreSQL JDBC 42.7.4; conditional DoS if a configured PostgreSQL server supplies excessive SCRAM iteration counts. |
| CVE-2026-54291 | PostgreSQL JDBC 42.7.4; requires channel binding, not used in the validated connection. |
| CVE-2025-22235 | Spring Boot 3.3.5; affected `EndpointRequest.to()` matcher and `/null` route not found. |
| CVE-2026-40973 | Spring Boot 3.3.5; persistent servlet sessions are not enabled; advisory identifies 3.3.19 as the first unaffected boundary, unlike the scanner suggestion. |
| CVE-2025-22228 | Spring Security Crypto 6.3.4; current account creation/bootstrap rejects passwords over 72 UTF-8 bytes. No affected legacy hash was identified; applicability to accounts of unverified provenance remains indeterminate. |

The versions above remain in place. Fixed-version boundaries, Maven scopes, JAR presence, impact, mitigations, and official GHSA/Spring sources are recorded in the detailed register. The 15 medium and 5 low scan findings remain in the preserved raw scan output and were not suppressed.

## Independent application and network review

| ID | Severity | Finding and evidence | Status |
|---|---|---|---|
| NET-PG-01 | Medium | `docker-compose.yml` publishes `5432:5432` on host interfaces; reachability depends on network/firewall controls. | Preserved by D04; residual risk covered by D05 for local use only, behind required network/firewall controls. |
| NET-API-01 | Medium | `application.yml` configures HTTP without TLS; CP-04 observed a wildcard IPv6 listener. Credentials and bearer tokens require trusted networks or TLS at an ingress before public exposure. | Technical risk remains; covered by D05 for local use only, no public exposure, and no architecture change. |
| RATE-01 | Medium | No rate limiting was identified; login and public HTTP entry points are exposed to abuse if reachable. | Identified and not remediated; the residual risk is conditionally accepted under D05 for local development and demonstration only. Rate limiting remains required before any public deployment, which is not currently authorized. |
| AUTH-01 | Medium | JWT is signed and expires, but no server-side token revocation was identified; a stolen token may remain valid until expiration while the account is active. | Identified; no bypass was demonstrated and the residual risk is covered by D05 for local use only. |
| CVE-2025-22228 | High (CVSS v3: 7.4); low contextual likelihood; legacy-data applicability indeterminate. | Independent review confirmed the current create/bootstrap 72-byte validation. No affected legacy hash was identified; database provenance was not verified, and the original password length cannot be inferred from a BCrypt hash. | Identified and not remediated. No exploitation or affected legacy hash was demonstrated. Applicability to accounts of unverified provenance remains indeterminate; the finding is not applicable to hashes created through the observed V1 account creation and bootstrap flows. D05 conditionally accepts the residual risk for local development and demonstration only. Reassessment is mandatory before public deployment. |

HTTPS and rate limiting remain requirements before public deployment; this review did not implement V2 scope or change the approved network configuration.

## Validation and handling

The preserved prior complete Maven suite reported 55/55 passing with no failures, errors, or skips. CP-04 standalone validation separately confirmed Flyway V1/V2, one bootstrap ADMIN, health/OpenAPI, 35 expected HTTP responses, and persistence after restarting the API and isolated PostgreSQL. These results are recorded in [`VALIDATION_REPORT.md`](VALIDATION_REPORT.md); documentation-only changes did not trigger a new test run.

The source-only distribution excludes credentials, `.git`, build output, and editor metadata. No push or release was performed. D05 provides conditional residual-risk acceptance for local development/demonstration only; D06 authorized local commit consolidation and formal V1 closing on 2026-12-14, subject to the D05 conditions. Public deployment remains unauthorized.
