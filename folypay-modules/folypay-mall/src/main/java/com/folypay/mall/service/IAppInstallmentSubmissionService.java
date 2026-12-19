package com.folypay.mall.service;

import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.domain.vo.AppInstallmentSubmissionVo;

/**
 * 客户正式资料提交服务
 *
 * @author xiongdun
 * @since 2026/12/19
 */
public interface IAppInstallmentSubmissionService {

    /** 按订单号和requestId幂等补全原授信申请,超时后按原请求恢复。 */
    AppInstallmentSubmissionVo submit(String orderNo, AppInstallmentSubmitBo bo);
}
