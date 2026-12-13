package org.dromara.demo.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * ShardingOrder 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@TableName("t_order")
@Data
public class ShardingOrder {


    private Long orderId;

    private Long userId;

    private int totalMoney;
}
