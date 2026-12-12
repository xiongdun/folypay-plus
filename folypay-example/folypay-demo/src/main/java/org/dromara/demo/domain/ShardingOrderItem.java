package org.dromara.demo.domain;

import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * ShardingOrderItem 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@TableName("t_order_item")
@Data
public class ShardingOrderItem {

    private Long orderItemId;

    private Long orderId;

    private Long userId;

    private int totalMoney;
}
