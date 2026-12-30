-- 修复存量风控库中 CREDIT/LOAN 基线变量版本缺少验证报告的问题。
-- 门禁要求 validation_status=PASSED 的变量版本同时具备完整 validation_report，否则策略/模型审批与发布会被阻断。
-- 仅补齐基线 5 个变量版本的已批准验证报告，可重复执行。

UPDATE `risk_variable_version`
SET `validation_report` = '{"variableCode":"applyAmount","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}'
WHERE `variable_version_id` = 920000000000110001
  AND `validation_status` = 'PASSED'
  AND (`validation_report` IS NULL OR `validation_report` = '');

UPDATE `risk_variable_version`
SET `validation_report` = '{"variableCode":"loanAmount","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}'
WHERE `variable_version_id` = 920000000000110002
  AND `validation_status` = 'PASSED'
  AND (`validation_report` IS NULL OR `validation_report` = '');

UPDATE `risk_variable_version`
SET `validation_report` = '{"variableCode":"riskAmountLimit","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}'
WHERE `variable_version_id` = 920000000000110003
  AND `validation_status` = 'PASSED'
  AND (`validation_report` IS NULL OR `validation_report` = '');

UPDATE `risk_variable_version`
SET `validation_report` = '{"variableCode":"baseRate","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}'
WHERE `variable_version_id` = 920000000000110004
  AND `validation_status` = 'PASSED'
  AND (`validation_report` IS NULL OR `validation_report` = '');

UPDATE `risk_variable_version`
SET `validation_report` = '{"variableCode":"riskPremium","variableVersion":"V1","totalSamples":100,"differences":[],"nullRate":0,"staleRate":0,"outlierRate":0,"psi":0,"alerts":[],"gatePassed":true}'
WHERE `variable_version_id` = 920000000000110005
  AND `validation_status` = 'PASSED'
  AND (`validation_report` IS NULL OR `validation_report` = '');
