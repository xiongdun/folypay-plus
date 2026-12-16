package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskVariableSet;
import com.folypay.risk.domain.RiskVariableSetItem;
import com.folypay.risk.domain.RiskVariableVersion;
import com.folypay.risk.domain.bo.RiskVariableLineageBo;
import com.folypay.risk.domain.bo.RiskVariableSetBo;
import com.folypay.risk.domain.bo.RiskVariableSetItemBo;
import com.folypay.risk.domain.vo.RiskVariableSetVo;
import com.folypay.risk.mapper.RiskVariableMapper;
import com.folypay.risk.mapper.RiskVariableSetItemMapper;
import com.folypay.risk.mapper.RiskVariableSetMapper;
import com.folypay.risk.mapper.RiskVariableVersionMapper;
import com.folypay.risk.service.impl.RiskVariableSetItemServiceImpl;
import com.folypay.risk.service.impl.RiskVariableSetServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.context.support.StaticApplicationContext;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 变量集发布冻结和不可变离线测试。
 */
@DisplayName("风险变量集服务")
class RiskVariableSetServiceImplTest {

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("发布固定变量版本和制品哈希，发布后集合及明细均不可修改")
    void shouldFreezePublishedSetAndItems() {
        RiskVariableSetMapper setMapper = mock(RiskVariableSetMapper.class);
        RiskVariableSetItemMapper itemMapper = mock(RiskVariableSetItemMapper.class);
        RiskVariableVersionMapper versionMapper = mock(RiskVariableVersionMapper.class);
        RiskVariableMapper variableMapper = mock(RiskVariableMapper.class);
        IRiskVariableLineageService lineageService = mock(IRiskVariableLineageService.class);
        RiskVariableSetServiceImpl setService = new RiskVariableSetServiceImpl(
            setMapper, itemMapper, versionMapper, lineageService);
        RiskVariableSetItemServiceImpl itemService = new RiskVariableSetItemServiceImpl(
            itemMapper, setMapper, variableMapper, versionMapper);
        RiskVariableSet variableSet = validSet();
        RiskVariableSetItem item = validItem();
        RiskVariableVersion version = new RiskVariableVersion();
        version.setVariableVersionId(11L);
        version.setVariableId(1L);
        version.setVersionNo("V1");
        version.setVersionStatus("PUBLISHED");
        when(setMapper.selectById(1L)).thenReturn(variableSet);
        when(itemMapper.selectBySetId(1L)).thenReturn(List.of(item));
        when(versionMapper.selectById(11L)).thenReturn(version);
        when(setMapper.updateById(variableSet)).thenReturn(1);
        when(lineageService.insertByBo(any(RiskVariableLineageBo.class))).thenReturn(true);

        RiskVariableSetVo published = setService.publish(1L);
        String frozenHash = published.getArtifactHash();
        RiskVariableSetVo repeated = setService.publish(1L);

        RiskVariableSetBo changedSet = new RiskVariableSetBo();
        changedSet.setVariableSetId(1L);
        changedSet.setSetCode("APPLICATION_FEATURES");
        changedSet.setSetName("changed");
        changedSet.setVersionNo("V1");
        changedSet.setPurpose("STRATEGY");
        assertThrows(ServiceException.class, () -> setService.updateByBo(changedSet));
        RiskVariableSetItemBo newItem = new RiskVariableSetItemBo();
        newItem.setVariableSetId(1L);
        newItem.setVariableId(1L);
        newItem.setVariableVersionId(11L);
        newItem.setVariableCode("APPLICATION_COUNT");
        newItem.setVariableVersion("V1");
        newItem.setRequiredFlag("Y");
        newItem.setMissingPolicy("WAIT");
        assertThrows(ServiceException.class, () -> itemService.insertByBo(newItem));

        assertAll(
            () -> assertEquals("PUBLISHED", published.getVersionStatus()),
            () -> assertEquals(64, frozenHash.length()),
            () -> assertEquals(frozenHash, repeated.getArtifactHash()),
            () -> assertEquals("PUBLISHED", variableSet.getVersionStatus())
        );
        verify(setMapper, times(1)).updateById(variableSet);
        verify(lineageService, times(1)).insertByBo(any(RiskVariableLineageBo.class));
        verify(itemMapper, never()).insert(any(RiskVariableSetItem.class));
    }

    private RiskVariableSet validSet() {
        RiskVariableSet variableSet = new RiskVariableSet();
        variableSet.setVariableSetId(1L);
        variableSet.setSetCode("APPLICATION_FEATURES");
        variableSet.setSetName("申请特征集");
        variableSet.setVersionNo("V1");
        variableSet.setPurpose("STRATEGY");
        variableSet.setVersionStatus("DRAFT");
        return variableSet;
    }

    private RiskVariableSetItem validItem() {
        RiskVariableSetItem item = new RiskVariableSetItem();
        item.setItemId(101L);
        item.setVariableSetId(1L);
        item.setVariableId(1L);
        item.setVariableVersionId(11L);
        item.setVariableCode("APPLICATION_COUNT");
        item.setVariableVersion("V1");
        item.setAliasName("applicationCount");
        item.setSortNo(1);
        item.setRequiredFlag("Y");
        item.setMissingPolicy("WAIT");
        return item;
    }
}
