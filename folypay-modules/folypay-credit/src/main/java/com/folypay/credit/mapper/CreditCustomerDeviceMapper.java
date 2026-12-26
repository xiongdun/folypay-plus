package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.vo.CreditCustomerDeviceVo;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 进件设备/行为信息 数据层
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface CreditCustomerDeviceMapper extends BaseMapperPlus<CreditCustomerDevice, CreditCustomerDeviceVo> {

    /**
     * 按授信申请查询有效设备记录。
     *
     * @param applyId 授信申请ID
     * @return 设备记录列表
     */
    @Select("select * from credit_customer_device where del_flag = '0' and apply_id = #{applyId} order by id")
    List<CreditCustomerDevice> selectByApplyId(Long applyId);
}
