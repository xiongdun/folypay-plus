param([string]$Path = (Join-Path $PSScriptRoot 'simulation-materials-v1.json'))

$ErrorActionPreference = 'Stop'
$m = Get-Content -Raw -LiteralPath $Path | ConvertFrom-Json
if ($m.schemaVersion -ne 1 -or $m.productCode -ne 'INSTALLMENT_MX_STD') { throw '演练材料标识非法' }
if ($m.status -ne 'SIMULATION_ONLY' -or $m.productionEligible) { throw '演练材料不得声明为生产可用' }
if ($m.controlledFraudPolicy.automaticPassAllowed) { throw '受控反欺诈不得自动通过' }
if ($m.controlledFraudPolicy.scoreUse.automaticDecision) { throw '未校准反欺诈分不得自动决策' }
if ($m.controlledCreditPolicy.automaticPassAllowed -or $m.controlledCreditPolicy.automaticPricingAllowed) { throw '受控授信不得自动通过或定价' }
if ($m.controlledCreditPolicy.scoreUse.automaticDecision) { throw '未校准授信分不得自动决策' }
if ($m.controlledCreditPolicy.productConstraints.autoEffectiveFlag -ne 'N') { throw '受控授信必须禁止自动生效' }
if ($m.controlledFraudPolicy.hardRejectRules.Count -eq 0) { throw '缺少确认事实硬限制' }
foreach ($rule in $m.controlledFraudPolicy.hardRejectRules) {
  if ($rule.overrideAllowed) { throw "确认事实规则不得允许覆盖: $($rule.code)" }
  if ($rule.evidenceRequired.Count -eq 0) { throw "确认事实规则缺少证据: $($rule.code)" }
}
if ($m.dataContracts.Count -lt 7) { throw '数据契约不完整' }
foreach ($contract in $m.dataContracts) {
  if (-not $contract.ownerRole -or -not $contract.missingPath) { throw "数据契约缺少责任人角色或缺失路径: $($contract.domain)" }
}
foreach ($y in $m.outputDefinitions.PSObject.Properties) {
  if (-not $y.Value.observationPoint -or -not $y.Value.exclusions -or $y.Value.exclusions.Count -eq 0) { throw "Y 定义不完整: $($y.Name)" }
}
if ($m.postloanRehearsalPlans.Count -ne 2) { throw '缺少贷后 M1/M2 演练预案' }
$allowedActions = @('OBSERVE', 'MANUAL_CHECK', 'COLLECTION')
foreach ($plan in $m.postloanRehearsalPlans) {
  if ($plan.productCode -ne 'INSTALLMENT_MX_STD' -or $plan.releaseMode -ne 'SHADOW') { throw "贷后预案范围或模式非法: $($plan.strategyCode)" }
  if ($plan.definition.missingBehaviorScorePath -notin @('MANUAL_CHECK', 'OBSERVE')) { throw "贷后预案缺失评分路径不安全: $($plan.strategyCode)" }
  foreach ($action in $plan.definition.actions) {
    if ($action.type -notin $allowedActions) { throw "贷后演练不得包含高影响行动作: $($action.type)" }
  }
}
if (-not $m.promotionRestrictions.simulationCannotApprove -or -not $m.promotionRestrictions.technicalObservationCannotPromoteWithoutMatureOutcome) { throw '晋级限制未生效' }

[PSCustomObject]@{
  Material = "$($m.materialCode)/$($m.materialVersion)"
  Status = $m.status
  ProductionEligible = $m.productionEligible
  HardRejectRules = $m.controlledFraudPolicy.hardRejectRules.Count
  DataContracts = $m.dataContracts.Count
  OutputDefinitions = @($m.outputDefinitions.PSObject.Properties).Count
  PostloanPlans = $m.postloanRehearsalPlans.Count
  RuntimeConfiguredPostloanPlans = @($m.postloanRehearsalPlans | Where-Object { $_.configuredInRuntime }).Count
  AutomaticCreditDecision = 'FORBIDDEN'
  Promotion = 'BLOCKED_UNTIL_REAL_EVIDENCE'
} | Format-List
