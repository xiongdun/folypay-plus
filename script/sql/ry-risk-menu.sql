-- ----------------------------
-- FolyPay-Plus 风险决策平台字典与菜单权限初稿 MySQL 版
-- 目标库: ry-cloud (菜单/字典属 system 主库, 不在 ry-risk 执行)
-- 业务表脚本见 ry-risk.sql, 两个脚本需分别在不同库执行
-- 编号段: 菜单 1762900.., 字典类型 1763000.., 字典数据 1763100.. (全仓库静态检索未占用)
-- 幂等: 固定主键 + ON DUPLICATE KEY UPDATE 空更新, 重跑跳过主键/唯一键冲突且不覆盖人工配置
-- 离线初稿: 执行后仍需核对字典引用、角色授权、前端路由及接口 @SaCheckPermission
-- 回滚: 备份并确认未复用下列 ID 后, 按顺序取消注释执行
-- delete from sys_role_menu where menu_id between 1762900000000000001 and 1762900000000000999;
-- delete from sys_menu where menu_id between 1762900000000000001 and 1762900000000000999;
-- delete from sys_dict_data where dict_code between 1763100000000000001 and 1763100000000000999;
-- delete from sys_dict_type where dict_id between 1763000000000000001 and 1763000000000000999;
-- ----------------------------

-- ----------------------------
-- 1、风险管理菜单及按钮权限
-- ----------------------------
insert into sys_menu values (1762900000000000001, '风险管理', 0, 8, 'risk', null, '', 'N', 'Y', 'M', '0', '0', '', 'lock', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险决策平台目录') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000010, '风险决策', 1762900000000000001, 1, 'decision', 'risk/decision/index', '', 'N', 'N', 'C', '0', '0', 'risk:decision:list', 'documentation', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险决策查询与证据入口') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000011, '决策查询', 1762900000000000010, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000012, '决策回放', 1762900000000000010, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:replay', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '使用原快照及制品执行确定性回放') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000013, '敏感证据查看', 1762900000000000010, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:evidence', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '敏感证据独立授权并记录访问审计') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000014, '决策导出', 1762900000000000010, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:decision:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000020, '策略管理', 1762900000000000001, 2, 'strategy', 'risk/strategy/index', '', 'N', 'N', 'C', '0', '0', 'risk:strategy:list', 'tree-table', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '策略版本与发布管理') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000021, '策略查询', 1762900000000000020, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000022, '策略新增', 1762900000000000020, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000023, '策略修改', 1762900000000000020, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000024, '策略删除', 1762900000000000020, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000025, '策略发布', 1762900000000000020, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:publish', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '发布前必须完成静态校验、回归及审批') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000026, '发布审批', 1762900000000000020, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:approve', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000027, '灰度配置', 1762900000000000020, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:gray', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000028, '发布回滚', 1762900000000000020, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:strategy:rollback', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '通过新增发布记录回滚,不删除历史制品') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000030, '变量管理', 1762900000000000001, 3, 'variable', 'risk/variable/index', '', 'N', 'N', 'C', '0', '0', 'risk:variable:list', 'edit', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '变量定义、版本、血缘及变量集管理') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000031, '变量查询', 1762900000000000030, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000032, '变量新增', 1762900000000000030, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000033, '变量修改', 1762900000000000030, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000034, '变量删除', 1762900000000000030, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000035, '变量发布', 1762900000000000030, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:publish', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '发布前必须完成依赖、时点及离在线校验') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000036, '变量导出', 1762900000000000030, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:variable:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000040, '模型管理', 1762900000000000001, 4, 'model', 'risk/model/index', '', 'N', 'N', 'C', '0', '0', 'risk:model:list', 'chart', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '模型、版本、验证、部署与退役管理') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000041, '模型查询', 1762900000000000040, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000042, '模型新增', 1762900000000000040, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000043, '模型修改', 1762900000000000040, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000044, '模型删除', 1762900000000000040, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000045, '模型部署', 1762900000000000040, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:deploy', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '独立验证、制品哈希及部署审批通过后授权') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000046, '模型退役', 1762900000000000040, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:model:retire', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '退役保留历史版本、制品和调用证据') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000050, '人工复审', 1762900000000000001, 5, 'review', 'risk/review/index', '', 'N', 'N', 'C', '0', '0', 'risk:review:list', 'peoples', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '人工复审、双人复核及补件管理') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000051, '复审查询', 1762900000000000050, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000052, '任务领取', 1762900000000000050, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:claim', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000053, '任务分派', 1762900000000000050, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:assign', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000054, '复审提交', 1762900000000000050, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:submit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000055, '双人复核', 1762900000000000050, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:secondReview', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '复核人与复审人须满足岗位分离') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000056, '人工推翻', 1762900000000000050, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:override', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '合规硬限制不得通过此权限推翻') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000057, '补件处理', 1762900000000000050, 7, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:supplement', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000058, '任务关闭', 1762900000000000050, 8, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:review:close', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000060, '风险预警', 1762900000000000001, 6, 'alert', 'risk/alert/index', '', 'N', 'N', 'C', '0', '0', 'risk:alert:list', 'message', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '贷后预警与处置闭环') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000061, '预警查询', 1762900000000000060, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000062, '预警升级', 1762900000000000060, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:escalate', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000063, '预警降级', 1762900000000000060, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:downgrade', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000064, '预警关闭', 1762900000000000060, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:close', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000065, '处置发起', 1762900000000000060, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:action', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'risk仅发起建议或批准动作,credit执行信贷副作用') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000066, '处置重试', 1762900000000000060, 6, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:alert:retry', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '重试必须沿用原actionRequestId') on duplicate key update menu_id = menu_id;

insert into sys_menu values (1762900000000000070, '风险名单', 1762900000000000001, 7, 'list', 'risk/list/index', '', 'N', 'N', 'C', '0', '0', 'risk:list:list', 'list', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '黑灰白名单管理') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000071, '名单查询', 1762900000000000070, 1, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:query', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000072, '名单新增', 1762900000000000070, 2, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:add', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000073, '名单修改', 1762900000000000070, 3, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:edit', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000074, '名单删除', 1762900000000000070, 4, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:remove', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;
insert into sys_menu values (1762900000000000075, '名单导出', 1762900000000000070, 5, '', '', '', 'N', 'Y', 'F', '0', '0', 'risk:list:export', '#', '', '', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '') on duplicate key update menu_id = menu_id;

-- ----------------------------
-- 2、风险处理状态(ProcessStatus/risk_decision.process_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000001, '风险处理状态', 'risk_process_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险决策处理状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000001, 1, '待处理', 'PENDING', 'risk_process_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待处理') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000002, 2, '处理中', 'PROCESSING', 'risk_process_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '处理中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000003, 3, '等待必要数据', 'WAITING_DATA', 'risk_process_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '等待必要数据') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000004, 4, '处理成功', 'SUCCESS', 'risk_process_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '处理成功') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000005, 5, '技术处理失败', 'FAIL', 'risk_process_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '技术处理失败') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 3、风险决策场景(Scene/risk_decision.scene_code)
-- ----------------------------
insert into sys_dict_type values (1763000000000000002, '风险决策场景', 'risk_scene', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险决策场景列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000006, 1, '授信', 'CREDIT', 'risk_scene', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '授信') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000007, 2, '用信', 'LOAN', 'risk_scene', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '用信') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000008, 3, '额度调整', 'LIMIT_ADJUST', 'risk_scene', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '额度调整') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000009, 4, '贷后风险', 'POSTLOAN', 'risk_scene', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '贷后风险') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 4、风险业务结果(RiskResult/risk_decision.risk_result)
-- 无默认结果,不得将PASS作为初始或技术失败默认值
-- ----------------------------
insert into sys_dict_type values (1763000000000000003, '风险业务结果', 'risk_result', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险业务结果列表,与处理状态分离') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000010, 1, '通过', 'PASS', 'risk_result', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险通过') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000011, 2, '拒绝', 'REJECT', 'risk_result', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险拒绝') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000012, 3, '人工复审', 'MANUAL', 'risk_result', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '转人工复审') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000013, 4, '补件', 'SUPPLEMENT', 'risk_result', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '等待补充材料') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 5、风险最终标记(FinalFlag/risk_decision.final_flag)
-- ----------------------------
insert into sys_dict_type values (1763000000000000004, '风险最终标记', 'risk_final_flag', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '仅最终通过或拒绝为最终业务结论') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000014, 1, '是', 'Y', 'risk_final_flag', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '最终结论') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000015, 2, '否', 'N', 'risk_final_flag', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '非最终结论') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 6、风险变量缺失原因(MissingReason/risk_decision_feature.missing_reason)
-- ----------------------------
insert into sys_dict_type values (1763000000000000005, '风险变量缺失原因', 'risk_missing_reason', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '缺失原因列表,真实零值不属于缺失') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000016, 1, '无缺失', 'NONE', 'risk_missing_reason', '', 'success', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '无缺失') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000017, 2, '未采集', 'NOT_COLLECTED', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '尚未采集') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000018, 3, '授权缺失', 'NO_AUTH', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '缺少有效授权') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000019, 4, '不适用', 'NOT_APPLICABLE', 'risk_missing_reason', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '当前场景不适用') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000020, 5, '数据源超时', 'TIMEOUT', 'risk_missing_reason', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '数据源超时') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000021, 6, '获取失败', 'FETCH_ERROR', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '数据获取失败') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000022, 7, '数据源不可用', 'SOURCE_UNAVAILABLE', 'risk_missing_reason', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '数据源不可用') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 7、风险预警状态(AlertStatus/risk_alert.alert_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000006, '风险预警状态', 'risk_alert_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险预警状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000023, 1, '已打开', 'OPEN', 'risk_alert_status', '', 'warning', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已打开') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000024, 2, '已升级', 'ESCALATED', 'risk_alert_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已升级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000025, 3, '已降级', 'DOWNGRADED', 'risk_alert_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已降级') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000026, 4, '已关闭', 'CLOSED', 'risk_alert_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已关闭') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 8、风险处置类型(ActionType/risk_action.action_type)
-- ----------------------------
insert into sys_dict_type values (1763000000000000007, '风险处置类型', 'risk_action_type', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '实际信贷动作由credit执行') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000027, 1, '观察', 'OBSERVE', 'risk_action_type', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '持续观察') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000028, 2, '人工核查', 'MANUAL_CHECK', 'risk_action_type', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '人工核查') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000029, 3, '降低额度', 'REDUCE_LIMIT', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '降低额度') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000030, 4, '冻结额度', 'FREEZE', 'risk_action_type', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '冻结额度') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000031, 5, '解冻额度', 'UNFREEZE', 'risk_action_type', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '解冻额度') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000032, 6, '催收建议', 'COLLECTION', 'risk_action_type', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '催收建议') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 9、风险处置状态(ActionStatus/risk_action.action_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000008, '风险处置状态', 'risk_action_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险处置执行状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000033, 1, '待执行', 'PENDING', 'risk_action_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待执行') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000034, 2, '执行中', 'EXECUTING', 'risk_action_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '执行中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000035, 3, '执行成功', 'SUCCESS', 'risk_action_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '执行成功') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000036, 4, '执行失败', 'FAILED', 'risk_action_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '执行失败') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000037, 5, '待人工处理', 'MANUAL', 'risk_action_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待人工处理') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000038, 6, '已取消', 'CANCELED', 'risk_action_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已取消') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 10、风险发布状态(ReleaseStatus/risk_strategy_release.release_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000009, '风险发布状态', 'risk_release_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '策略或模型发布状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000039, 1, '待生效', 'PENDING', 'risk_release_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待生效') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000040, 2, '生效', 'ACTIVE', 'risk_release_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '生效') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000041, 3, '暂停', 'PAUSED', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '暂停') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000042, 4, '停止', 'STOPPED', 'risk_release_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '停止') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000043, 5, '已回滚', 'ROLLED_BACK', 'risk_release_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已回滚') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000044, 6, '已结束', 'FINISHED', 'risk_release_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已结束') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 11、Outbox状态(OutboxStatus/risk_outbox_event.publish_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000010, '风险Outbox状态', 'risk_outbox_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'Outbox事件发布状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000045, 1, '待发布', 'PENDING', 'risk_outbox_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待发布') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000046, 2, '发布中', 'SENDING', 'risk_outbox_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '发布中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000047, 3, '发布成功', 'SUCCESS', 'risk_outbox_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '发布成功') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000048, 4, '发布失败', 'FAIL', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '发布失败') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000049, 5, '死信', 'DEAD', 'risk_outbox_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '死信') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 12、风险复审状态(ReviewStatus/risk_review_task.task_status)
-- ----------------------------
insert into sys_dict_type values (1763000000000000011, '风险复审状态', 'risk_review_status', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '人工复审任务状态列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000050, 1, '待领取', 'PENDING', 'risk_review_status', '', 'info', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待领取') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000051, 2, '已领取', 'CLAIMED', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已领取') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000052, 3, '复审中', 'IN_REVIEW', 'risk_review_status', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '复审中') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000053, 4, '等待补件', 'WAITING_SUPPLEMENT', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '等待补件') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000054, 5, '待双人复核', 'PENDING_SECOND_REVIEW', 'risk_review_status', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '待双人复核') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000055, 6, '已通过', 'APPROVED', 'risk_review_status', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已通过') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000056, 7, '已拒绝', 'REJECTED', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已拒绝') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000057, 8, '已关闭', 'CLOSED', 'risk_review_status', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已关闭') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000058, 9, '已超时', 'TIMEOUT', 'risk_review_status', '', 'danger', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '已超时') on duplicate key update dict_code = dict_code;

-- ----------------------------
-- 13、风险变量来源(VariableSource/risk_variable.source_type)
-- ----------------------------
insert into sys_dict_type values (1763000000000000012, '风险变量来源', 'risk_variable_source', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '风险变量来源类型列表') on duplicate key update dict_id = dict_id;
insert into sys_dict_data values (1763100000000000059, 1, '上下文', 'CONTEXT', 'risk_variable_source', '', 'primary', 'Y', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '请求上下文') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000060, 2, '派生', 'DERIVED', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '派生计算') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000061, 3, '外部', 'EXTERNAL', 'risk_variable_source', '', 'warning', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '外部数据源') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000062, 4, 'Redis', 'REDIS', 'risk_variable_source', '', 'primary', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, 'Redis近线状态') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000063, 5, '离线', 'OFFLINE', 'risk_variable_source', '', 'info', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '离线数据') on duplicate key update dict_code = dict_code;
insert into sys_dict_data values (1763100000000000064, 6, '模型', 'MODEL', 'risk_variable_source', '', 'success', 'N', 1761000000000000103, 1761100000000000001, sysdate(), null, null, '模型输出') on duplicate key update dict_code = dict_code;
