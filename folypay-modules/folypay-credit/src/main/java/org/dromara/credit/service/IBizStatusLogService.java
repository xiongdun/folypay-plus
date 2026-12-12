package org.dromara.credit.service;

import org.dromara.credit.domain.vo.BizStatusLogVo;

import java.util.List;

/**
 * 单据状态变更记录 服务层
 *
 * @author folypay
 */
public interface IBizStatusLogService {

    /**
     * 记录状态变迁(前后状态/操作人/原因)
     */
    void record(String bizType, Long bizId, String bizNo, String field, String fromStatus, String toStatus, String reason, String operator);

    /**
     * 按业务单据查询状态变更记录
     */
    List<BizStatusLogVo> selectByBiz(String bizType, String bizNo);

}
