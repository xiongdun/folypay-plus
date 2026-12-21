# Verification evidence

## 2026-12-20 result

- OpenSpec: `openspec validate migrate-credit-admin-operations --strict` → valid.
- Task progress: **34/34 complete**.
- Page/API/permission/state audit: [implementation-matrix.md](./implementation-matrix.md).
- Browser screenshots retained under [e2e-evidence](./e2e-evidence).

## Baseline and workspace permission repair

- Baseline command: `mvn -pl folypay-modules/folypay-credit -am test -DskipTests=false`.
- First run was denied writing `folypay-common-core/target` by Windows file permissions. The bundled `diagnose-windows-sandbox-acl.ps1` repaired the missing signed-in-user full-control grants inside `D:\code\folypay-plus`; original confined write was verified OK, then the command was rerun.
- Baseline before this change: credit **233 tests, 0 errors, 1 failure, 52 suites**.
- Baseline failure: `CreditRiskEventFactoryTest.postloanWritesAreTransactionalAndOnlyWriteOffEmitsAfterVerification` asserted old `@Transactional` placement on `LoanApplyServiceImpl.disburse` / `RepayApplyServiceImpl.deduct`. Current payment architecture keeps external payment creation outside a local transaction while `RepaymentPostingService` owns the local posting transaction. The stale test was aligned to those real boundaries; no production transaction semantics were weakened.

## Automated verification

- Backend command: `mvn -pl folypay-modules/folypay-credit -am test`
  - Final result: **credit module 260 tests, 0 failures, 0 errors, 0 skipped**; upstream `folypay-mall` 223 tests passed.
  - Admin test classes: `CreditAdminMenuConsistencyTest`, `CreditAdminWorkflowH2Test` (10 tests), `CreditAdminServiceTest` (7), `CreditAdminSecurityContractTest` (3), `CreditAdminQueryPlanTest` (2), plus updated `CreditProductServiceImplTest`.
  - H2/unit coverage now also includes post-success replay after version advanced for grant approve, line freeze, loan disburse, and repayment deduct; these tests caught and locked down the replay bug fixed during live acceptance.
- Frontend commands in `plus-ui`:
  - `pnpm exec vue-tsc --noEmit` → passed.
  - `pnpm lint` (oxlint, 450 files) → 0 warnings, 0 errors.
  - `pnpm exec vitest run` → **27 files, 248 tests passed**.
  - `pnpm build:dev` → passed.

## Live browser / API acceptance (8.1–8.3)

### Environment

- Configured dev infrastructure was reachable: MySQL `94.74.74.198:3306`, Nacos/Redis on `149.232.136.182`; existing gateway/auth/system were live. Credit was not deployed, so the current packaged credit service was started locally on port 9240.
- To avoid touching shared business data, a new isolated database **`polypay_plus_credit_admin_e2e`** was created by cloning the 32-table base schema and applying current credit migrations. The admin SQL index collision found during this real migration was fixed: five indexes already created by base/risk/installment scripts are no longer recreated by `ry-credit-admin.sql`.
- Local credit used `risk.client.mode=mock` and explicit non-production mock payment channels; these are local test launch arguments only, not repository defaults. Existing real system/auth/gateway and Redis sessions were used for login, menu and permission checks.
- Headless Chrome drove the built `plus-ui` bundle through a local reverse proxy: `/auth`, `/system` went to the real gateway; `/credit` went to the local credit service with the gateway's `SA-SAME-TOKEN` header read from shared Redis.
- Real role/browser checks used six temporary users/roles and menu assignments created through `sys_menu`/`sys_role_menu`; exact credentials are not recorded here. Roles: readonly (self data scope), approver, line, collection, funding, audit. Built-in `admin` acted as the second reviewer for dual-review commands.
- Remote risk/mall/resource providers were absent, so degradation was tested against real absence, not a mocked success response: grant/loan detail showed `风险摘要暂不可用，信贷主数据仍可查看`; audit risk evidence returned `summary.status=UNAVAILABLE, data=null`.

### Real browser / API results

| Flow | Observed result |
| --- | --- |
| Read-only role | Sidebar showed all 10 credit pages; product list saw its own `E2E_CASH_01`; direct product `502` (owned by admin) returned `产品不存在`; product list for full-scope approver saw 2 products, readonly saw 1. Direct sensitive customer detail, intake raw payload and grant approve returned **403 没有访问权限**. |
| Approver + dual review | `e2e_credit_approver` approved `CA-E2E-001` in the real UI with opinion `E2E审批通过-20261220`; status became `EFFECTIVE`, contract and 5,000.00 line were created. Override for `CA-E2E-002` was submitted in UI with amount 4,500 / term 8 / rate 0.12; self-review was rejected by backend (`申请人与复核人不能相同`) and UI showed `申请人不能自审`; `admin` clicked review `批准` in the browser and the review became `EXECUTED`, apply became `EFFECTIVE` with contract 4,500.00 and line 4,500.00. |
| Line role | UI submitted adjustment 5,000 → 6,000 (pending review, total still 5,000); `admin` clicked `批准并执行`; total became 6,000.00 and an `ADJUST` log with `REVIEW:<id>` was appended. UI then froze (version 2) and unfroze (version 3) the account; real API freeze replay returned `idempotentReplay=true`, version 4, `FROZEN`, and only one freeze log for that request; a new unfreeze returned version 5 `NORMAL`. |
| Funding — loan | Approver approved loan `LA-E2E-001` (APPLYING → TO_DISBURSE); funding role clicked `放款 / 按原交易恢复` in UI. Loan became `DISBURSED`; payment order became `SUCCESS / POSTED`; one loan contract and 6 schedules were generated. |
| Funding — repayment | On a second isolated repayment chain, verify API returned `VERIFIED`; one `SUCCESS` repay record was created (principal 200.00, interest 4.00); schedule 1 became `PAID` with remain 0, schedules 2/3 remained open. Replaying the same verify request returned `idempotentReplay=true`; record count stayed 1. |
| Collection role | Queue returned 2 real overdue contracts. Collection role clicked `领取` for `LN-E2E-REPAY-001`; case became `ASSIGNED` with owner `e2e_credit_collection`. In detail UI the role saved a manual follow-up; API record has `collectionType=CALL`, `deliveryStatus=MANUAL_REGISTERED`, `recordSource=MANUAL_REGISTERED`, promise result `已联系-客户承诺还款`; UI explicitly states no supplier-send success is shown/recorded. |
| Audit role | Audit page loaded `CREDIT / 601` from query parameters with real events. API timeline `CREDIT/601` had 7 events: `NODE=1, STATUS=3, APPROVAL=2, CONTRACT=1`. `LOAN/8201` timeline had 8 events: `CONTRACT=1, SCHEDULE=3, PAYMENT=1, LINE=1, WRITE_OFF=1, COLLECTION=1`, including post-approval refund/verify/collection facts. Audit UI clicked risk evidence and rendered `风险摘要暂不可用` / `UNAVAILABLE`. |
| Duplicate / version | Real grant approve replay returned `idempotentReplay=true`; same requestId with a different opinion returned `同一请求号已用于不同的命令或参数`; a new requestId using stale apply version returned `授信申请版本已变化，请刷新后重试`. Stale line version likewise returned `额度版本已变化，请刷新后重试`. Same requestId repayment verify replay returned first result without a second record. |

### Idempotency gap found and fixed during live acceptance

- Live replay exposed that several admin commands checked `expectedVersion` / state **before** `CreditAdminCommandExecutor.execute(...)`. After the first success advanced the version, retrying the same requestId incorrectly failed instead of returning the first receipt.
- Fixed by moving version/state validation inside the executor action (grant approve/reject, grant/line review requests, line freeze/unfreeze, intake recover, loan approve, repayment verify) and by wrapping loan disburse and repayment deduct with the idempotency executor.
- Added H2 regressions proving post-success replays return the first result and call the domain service only once; full suite remains green.

### Other live-discovered fixes

- `CreditPaymentOrderVo` lacked `@AutoMapper(target = CreditPaymentOrder.class)`; once a real payment order existed, loan detail failed with `cannot find converter from CreditPaymentOrder to CreditPaymentOrderVo`. Added the annotation, regenerated the MapStruct converter in the packaged jar, and verified live loan/payment detail.
- Product admin list/detail/lifecycle did not apply data scope. Added `@DataPermission` mapper methods (`create_dept` / `create_by`) and routed product service list/detail/update/lifecycle lookups through them. Live check: readonly saw 1 product and `产品不存在` for admin-owned `502`; approver saw 2.
- Hidden detail routes used the same parent path as list menu routes (e.g. `/credit/collection` with child `:loanContractId`), so a full reload of a list page matched the childless Layout route and rendered an empty main pane. Changed the six routes to full parameter paths (`/credit/collection/:loanContractId` etc.) and added a Vitest route-shadow regression. Rebuilding the frontend then rendered the collection list/claim/follow-up correctly.
- `ry-credit-admin.sql` failed its first real migration because five index names already existed in base/risk/installment schemas. Removed those duplicate `create index` statements and widened the index plan test to check the combined migration set.

### Rollback and cleanup evidence (8.3)

- Executed `script/sql/ry-credit-admin-menu-rollback.sql` against the test system DB after all real commands completed.
- With the **same in-flight tokens** (not re-login): `getRouters` credit route nodes went **1 → 0**; readonly `GET /credit/admin/product/list` still returned **200, total 1**; audit `GET /credit/admin/audit/timeline/CREDIT/601` still returned **200, 7 events** with identical source counts (`NODE=1, STATUS=3, APPROVAL=2, CONTRACT=1`). Thus active tokens could query in-flight work and audit records survived the menu/permission rollback.
- After verification, temporary system roles/users were deleted; final system DB probe: menu rows in new range `0`, role rows `0`, user rows `0`, role-menu links `0`, role keys `null`. Shared `polypay_plus_credit` business DB was not modified; the isolated `polypay_plus_credit_admin_e2e` DB remains available for inspection/cleanup if desired.
- E2E DB aggregate after acceptance: 14 admin commands, 2 reviews both `EXECUTED`, 2 access-log rows, 3 credit applies (2 effective), 2 disbursed loans, 2 loan contracts, 1 repay record, 1 manual collection record, 1 posted payment order. Browser screenshots retained in [e2e-evidence](./e2e-evidence).
