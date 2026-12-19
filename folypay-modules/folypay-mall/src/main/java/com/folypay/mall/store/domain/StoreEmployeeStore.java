package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 员工与门店的授权映射。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_employee_store")
public class StoreEmployeeStore extends BaseEntity {
    @TableId(value = "mapping_id")
    private Long mappingId;
    private Long employeeId;
    private Long storeId;
    private String status;
    private String permissions;
}
