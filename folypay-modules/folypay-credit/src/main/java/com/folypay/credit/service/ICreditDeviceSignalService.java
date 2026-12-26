package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.vo.CreditDeviceViewVo;

import java.util.List;

/**
 * 设备指纹与环境信号接收、去重、存储与脱敏查询服务。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
public interface ICreditDeviceSignalService {

    /**
     * 设备指纹能力是否开启。
     *
     * @return 开启返回 true
     */
    boolean isEnabled();

    /**
     * 按授信申请编号接收设备信号。
     *
     * @param applyNo 授信申请编号
     * @param info    设备指纹与环境信号
     * @return 保存后的设备记录
     */
    CreditCustomerDevice receive(String applyNo, DeviceInfo info);

    /**
     * 进件流程中对已确定申请与客户接收设备信号。
     *
     * @param applyId    授信申请ID
     * @param customerId 客户ID
     * @param basic      客户基本信息(可为空)
     * @param info       设备指纹与环境信号
     * @return 保存后的设备记录
     */
    CreditCustomerDevice receive(Long applyId, Long customerId, CustomerBasicInfo basic, DeviceInfo info);

    /**
     * 按授信申请编号查询脱敏后的设备信号列表。
     *
     * @param applyNo 授信申请编号
     * @return 脱敏设备视图
     */
    List<CreditDeviceViewVo> queryByApplyNo(String applyNo);
}
