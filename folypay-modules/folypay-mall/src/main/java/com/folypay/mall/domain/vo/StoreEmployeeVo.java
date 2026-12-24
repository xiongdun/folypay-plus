package com.folypay.mall.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 后台门店员工视图，不返回密码摘要。 */
@Data
public class StoreEmployeeVo implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long employeeId;
    private String username;
    private String employeeName;
    private String status;
    private String channel;
    private List<Long> storeIds = new ArrayList<>();
    private List<String> storeNames = new ArrayList<>();
    private List<String> permissions = new ArrayList<>();
    private LocalDateTime createTime;
}
