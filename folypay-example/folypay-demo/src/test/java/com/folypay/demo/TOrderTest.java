package com.folypay.demo;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.demo.domain.ShardingOrder;
import com.folypay.demo.mapper.ShardingOrderMapper;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * TOrderTest 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@SpringBootTest
@Tag("exclude")
class TOrderTest {

    @Autowired
    ShardingOrderMapper torderMapper;


    @Test
    void find() {
        //Order order = orderMapper.selectById(1640990702722723841L);
    }

    @Test
    void page() {
        Page<ShardingOrder> page = new Page<>();
        page.setCurrent(3L);
        QueryWrapper<ShardingOrder> queryWrapper = new QueryWrapper<>();
        queryWrapper.orderByAsc("order_id");
        torderMapper.selectPage(page, queryWrapper);
        System.out.println(page.getTotal());
        for (ShardingOrder order : page.getRecords()) {
            System.out.print(order.getTotalMoney() + " ");
        }
    }

    @Test
    void insert() {
        for (Long i = 1L; i <= 100L; i++) {
            ShardingOrder torder = new ShardingOrder();
            torder.setUserId(i);
            torder.setTotalMoney(100 + Integer.parseInt(i + ""));
            torderMapper.insert(torder);
        }

    }


}
