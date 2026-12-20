package com.folypay.mall.store.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.domain.BaseEntity;
import lombok.Data;
import lombok.EqualsAndHashCode;

/** 内部门店员工映射。 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("store_employee")
public class StoreEmployee extends BaseEntity {
    @TableId(value = "employee_id")
    private Long employeeId;
    private String username;
    private String passwordHash;
    private String employeeName;
    private String status;
    private String channel;
}
