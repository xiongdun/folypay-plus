param(
  [string]$Path = (Join-Path $PSScriptRoot 'production-policy-pack-v1.json')
)

$ErrorActionPreference = 'Stop'
$pack = Get-Content -Raw -LiteralPath $Path | ConvertFrom-Json

if ($pack.schemaVersion -ne 1) { throw 'schemaVersion 必须为 1' }
if ($pack.product.productCode -ne 'INSTALLMENT_MX_STD') { throw '策略包产品不匹配' }
if ($pack.product.currency -ne 'MXN') { throw '币种必须为 MXN' }

$required = @('productRiskConfig', 'variableSets', 'strategies', 'models', 'lists', 'postloan')
foreach ($name in $required) {
  if ($null -eq $pack.assets.$name) { throw "缺少策略包资产: $name" }
}

$config = $pack.assets.productRiskConfig.constraints
if ($config.autoEffectiveFlag -ne 'N') { throw '首版策略包禁止自动授信生效' }
if ($config.riskPremiumCap -ne 0) { throw '首版风险溢价上限必须为 0' }
if ($config.minDownPaymentRate -ne 0.10 -or $config.maxDtiRate -ne 0.40) { throw '首版首付或 DTI 边界偏离批准基线' }
foreach ($model in $pack.assets.models) {
  if ($model.allowedForFinalDecision) { throw "候选模型不得用于最终决定: $($model.code)" }
}

$missingAssets = @()
foreach ($strategy in $pack.assets.strategies) {
  if ($strategy.required -and $strategy.status -ne 'PRESENT') { $missingAssets += $strategy.key }
}
foreach ($model in $pack.assets.models) {
  if ($model.required -and $model.status -ne 'PRESENT') { $missingAssets += $model.code }
}
if ($pack.assets.lists.required -and $pack.assets.lists.status -ne 'PRESENT') { $missingAssets += 'productionList' }
if ($pack.assets.postloan.m1Shadow.required -and $pack.assets.postloan.m1Shadow.status -ne 'PRESENT') { $missingAssets += 'postloanM1Shadow' }

$pendingApprovals = @($pack.approvals.PSObject.Properties | Where-Object { $_.Value -ne 'APPROVED' } | ForEach-Object { $_.Name })
$missingEvidence = @($pack.evidence.PSObject.Properties | Where-Object { $_.Value -ne 'PRESENT' } | ForEach-Object { $_.Name })
$computedReady = $missingAssets.Count -eq 0 -and $pendingApprovals.Count -eq 0 -and $missingEvidence.Count -eq 0
$expectedState = if ($computedReady) { 'READY_FOR_REVIEW' } else { 'NOT_READY' }
if ($pack.state -ne $expectedState) { throw "策略包状态不一致: declared=$($pack.state), computed=$expectedState" }
if (-not $pack.readyDefinition.requiredAssetsPresent -and $missingAssets.Count -eq 0) { throw 'readyDefinition 未随资产完成更新' }

[PSCustomObject]@{
  Bundle = "$($pack.bundleCode)/$($pack.bundleVersion)"
  Product = $pack.product.productCode
  State = $pack.state
  MissingRequiredAssets = ($missingAssets -join ',')
  PendingApprovals = ($pendingApprovals -join ',')
  MissingEvidence = ($missingEvidence -join ',')
  CandidateModelsFinalDecision = 'FORBIDDEN'
} | Format-List
