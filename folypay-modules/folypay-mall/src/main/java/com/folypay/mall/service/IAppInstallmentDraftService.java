package com.folypay.mall.service;

import com.folypay.mall.domain.bo.AppInstallmentDraftSaveBo;
import com.folypay.mall.domain.vo.AppInstallmentDraftVo;

import java.util.List;

/**
 * 客户分期分步草稿服务
 *
 * @author xiongdun
 * @since 2026/12/19
 */
public interface IAppInstallmentDraftService {

    /** 查询当前客户指定订单的全部分步草稿。 */
    List<AppInstallmentDraftVo> list(String orderNo);

    /** 查询当前客户指定订单的一个分步草稿,不存在时返回版本0的空草稿。 */
    AppInstallmentDraftVo get(String orderNo, String section);

    /** 按订单、当前客户和分步独立保存草稿。 */
    AppInstallmentDraftVo save(String orderNo, String section, AppInstallmentDraftSaveBo bo);
}
