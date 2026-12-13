package org.dromara.credit.service;

import java.util.Map;

/**
 * 审计回放 服务层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface IAuditService {

    /**
     * 按业务单据回放全链路留痕(节点执行/审批/状态变更/额度流水/催收)
     *
     * @param bizType 业务类型
     * @param bizNo   业务单据号
     * @return 各留痕表的分组数据
     */
    Map<String, Object> trace(String bizType, String bizNo);

}
