package com.folypay.risk;

import com.folypay.common.mybatis.handler.InjectionMetaObjectHandler;
import com.folypay.risk.domain.RiskDecision;
import org.apache.ibatis.reflection.MetaObject;
import org.apache.ibatis.reflection.SystemMetaObject;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

/**
 * 直接执行真实 MetaObjectHandler 的离线填充测试，不经过 Mapper、不连接数据库。
 */
@DisplayName("risk BaseEntity 真实自动填充")
class RiskAuditFillTest {

    private final InjectionMetaObjectHandler handler = new InjectionMetaObjectHandler();

    @Test
    @DisplayName("无登录上下文时插入填充使用真实默认用户回退")
    void shouldInsertFillWithoutLoginContext() {
        LocalDateTime requestedCreateTime = LocalDateTime.of(2026, 12, 15, 8, 0);
        RiskDecision entity = new RiskDecision();
        entity.setCreateTime(requestedCreateTime);
        MetaObject metaObject = SystemMetaObject.forObject(entity);

        handler.insertFill(metaObject);

        assertAll(
            () -> assertEquals(requestedCreateTime, entity.getCreateTime()),
            () -> assertEquals(requestedCreateTime, entity.getUpdateTime()),
            () -> assertEquals(-1L, entity.getCreateBy()),
            () -> assertEquals(-1L, entity.getUpdateBy()),
            () -> assertEquals(-1L, entity.getCreateDept())
        );
    }

    @Test
    @DisplayName("更新填充只改变更新审计字段")
    void shouldUpdateFillWithoutLoginContext() {
        LocalDateTime createTime = LocalDateTime.of(2026, 12, 15, 8, 0);
        RiskDecision entity = new RiskDecision();
        entity.setCreateDept(10L);
        entity.setCreateBy(20L);
        entity.setCreateTime(createTime);
        MetaObject metaObject = SystemMetaObject.forObject(entity);

        handler.updateFill(metaObject);

        assertAll(
            () -> assertEquals(10L, entity.getCreateDept()),
            () -> assertEquals(20L, entity.getCreateBy()),
            () -> assertEquals(createTime, entity.getCreateTime()),
            () -> assertEquals(-1L, entity.getUpdateBy()),
            () -> assertNotNull(entity.getUpdateTime())
        );
    }
}
