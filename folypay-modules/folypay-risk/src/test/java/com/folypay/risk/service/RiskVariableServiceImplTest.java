package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskVariable;
import com.folypay.risk.domain.bo.RiskVariableBo;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.service.impl.RiskVariableServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 变量编码永久唯一语义离线测试。
 */
@DisplayName("风险变量定义服务")
class RiskVariableServiceImplTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("已存在编码不得重复登记，已有变量也不得改编码")
    void shouldRejectVariableCodeReuseOrRename() {
        RiskVariableMapper mapper = mock(RiskVariableMapper.class);
        RiskVariableServiceImpl service = new RiskVariableServiceImpl(mapper);
        RiskVariable existing = new RiskVariable();
        existing.setVariableId(1L);
        existing.setVariableCode("APPLICATION_COUNT");
        when(mapper.selectByCode("APPLICATION_COUNT")).thenReturn(existing);
        when(mapper.selectById(1L)).thenReturn(existing);

        assertThrows(ServiceException.class, () -> service.insertByBo(validBo("APPLICATION_COUNT")));
        RiskVariableBo renamed = validBo("NEW_CODE");
        renamed.setVariableId(1L);
        assertThrows(ServiceException.class, () -> service.updateByBo(renamed));
        assertThrows(ServiceException.class, () -> service.deleteWithValidByIds(java.util.List.of(1L), true));

        verify(mapper, never()).insert(any(RiskVariable.class));
        verify(mapper, never()).updateById(any(RiskVariable.class));
        assertEquals("APPLICATION_COUNT", existing.getVariableCode());
    }

    private RiskVariableBo validBo(String code) {
        RiskVariableBo bo = new RiskVariableBo();
        bo.setVariableCode(code);
        bo.setVariableName("申请次数");
        bo.setBusinessDefinition("统计窗口内申请次数");
        bo.setDataType("NUMBER");
        bo.setSourceType("DERIVED");
        return bo;
    }
}
