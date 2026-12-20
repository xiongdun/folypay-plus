# Verification evidence

## 2026-12-20 implementation result

- OpenSpec: `openspec validate migrate-credit-admin-operations --strict` → valid.
- Task progress: **31/34 complete**; 8.1–8.3 remain unchecked (blocked on live role/browser/test-role environment, see below).
- Page/API/permission/state audit: [implementation-matrix.md](./implementation-matrix.md).

## Baseline and workspace permission repair

- Baseline command: `mvn -pl folypay-modules/folypay-credit -am test -DskipTests=false`.
- First run was denied writing `folypay-common-core/target` by Windows file permissions. The bundled `diagnose-windows-sandbox-acl.ps1` repaired the missing signed-in-user full-control grants inside `D:\code\folypay-plus`; original confined write was verified OK, then the command was rerun.
- Baseline before this change: credit **233 tests, 0 errors, 1 failure, 52 suites**.
- Baseline failure: `CreditRiskEventFactoryTest.postloanWritesAreTransactionalAndOnlyWriteOffEmitsAfterVerification` asserted old `@Transactional` placement on `LoanApplyServiceImpl.disburse` / `RepayApplyServiceImpl.deduct`. Current payment architecture intentionally leaves those methods non-transactional around external payment creation, while local posting/markDeducted retains explicit transactional boundaries. The stale test was aligned to the real transaction boundaries in `RepaymentPostingService`; no production transaction semantics were weakened. It passes in the final suite.

## Backend verification

- Command: `mvn -pl folypay-modules/folypay-credit -am test`
- Final result: **credit module 256 tests, 0 failures, 0 errors, 0 skipped, 57 suites**; upstream `folypay-mall` 223 tests also passed.
- New test classes (all discovered by Surefire):
  - `CreditAdminMenuConsistencyTest` — executes the MySQL menu/dict SQL in H2, verifies C-menu components exist, lazy detail routes exist, menu button permissions equal controller `@SaCheckPermission` sets, MySQL/PostgreSQL permission lists agree, and rollback scripts exist.
  - `CreditAdminWorkflowH2Test` — real H2 transaction tests for request-id idempotency, failure rollback without receipt, double-review self-approval rejection, approved action executed once, replay/idempotent review decision, stale line version rejection, concurrent collection claim (one winner), append-only follow-up idempotency, real aggregated overdue queue SQL and 100-row maximum page clamping.
  - `CreditAdminServiceTest` — payload summary never contains sensitive values; risk summary excludes raw variables/extensions; risk/mall failures return local `UNAVAILABLE`; customer detail hides image URLs/raw verification response while sensitive endpoint audits access; customer sensitive search without permission is denied and audited; grant normal approval rejects risk-suggestion overrides and override request only opens review; no-record audit timeline stays empty (no synthetic nodes).
  - `CreditAdminSecurityContractTest` — every admin endpoint has explicit `@SaCheckPermission`; management writes have `@Log`; admin data queries declare `create_dept`/`create_by` data scope; cross-service references have bounded timeout and zero automatic retry.
  - `CreditAdminQueryPlanTest` — required business-number/date/timeline indexes present in MySQL and PostgreSQL scripts; queue aggregation uses DB group-by/bounded limit; queue page path has no per-record Dubbo; audit timeline does not inject risk/mall remote services.
  - `CreditProductServiceImplTest` — completeness gates on shelf, invalid transitions/stale version rejected, archive path does not delete history; product update cannot change status.

## Frontend verification

- `pnpm exec vue-tsc --noEmit`: passed.
- `pnpm lint` (oxlint src, 450 files): **0 warnings, 0 errors**.
- `pnpm exec vitest run`: **27 files, 247 tests, 0 failures**.
- `pnpm build:dev`: passed (development bundle built).
- New frontend tests:
  - `adminApi.spec.ts` — all product/customer/intake/line/grant/loan/repayment/collection/audit API paths, dedicated POST command payloads with requestId/version/reason, no force-success/generic-status/money-modification functions.
  - `creditShared.spec.ts` — date-range params/reset, shared list loading, idempotent request-id reuse/clear, status/amount/percentage mapping, unauthorized action hiding helper, partial degradation text, compile checks for shared unavailable/empty/detail-section/status components.
  - `creditPages.spec.ts` — all 15 credit management SFCs compile; permission directives cover read/sensitive/approval/line/funding-recovery/collection/audit; no force-success buttons or generic status handlers; action pages requery and reuse idempotency; sensitive sections are lazy and independently permissioned; collection UI never claims supplier send success.

## Blocked: real-role browser E2E / grayscale (8.1–8.3)

- Environment probe on 2026-12-20: no `docker` command; only the DSH GUI port `127.0.0.1:53328` was listening among checked service ports (3306/5432/6379/8848/8080/80/443). No running `folypay-credit`/`mall`/`risk` services, system test database, Nacos/Redis, or configured read-only/approver/line/collection/funding/audit test roles/credentials are available in this session.
- Therefore real browser E2E, real data acceptance, and gradual role rollout/rollback were not executed and tasks 8.1–8.3 remain unchecked. They require deploying the built backend/frontend plus system/credit DB migrations and six test roles, then running the scenario matrix in the environment.
