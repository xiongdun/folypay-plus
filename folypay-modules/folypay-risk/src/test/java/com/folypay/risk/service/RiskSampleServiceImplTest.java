package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskSampleBo;
import com.folypay.risk.domain.vo.RiskSampleVo;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskSampleServiceImpl;
import io.github.linpeilie.Converter;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import com.baomidou.mybatisplus.core.MybatisConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.StaticApplicationContext;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("风险样本观察点、观察期和表现期登记")
class RiskSampleServiceImplTest {

    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final IRiskSampleLabelService labelService = mock(IRiskSampleLabelService.class);
    private final RiskSampleServiceImpl service = new RiskSampleServiceImpl(sampleMapper, yDefMapper, labelService);

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("DPD30");
        yDef.setVersionNo("V1");
        yDef.setYStatus("PUBLISHED");
        yDef.setObservationDays(30);
        yDef.setPerformanceDays(90);
        when(yDefMapper.selectById(30L)).thenReturn(yDef);
        when(sampleMapper.insert(any(RiskSample.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskSample.class).setSampleId(100L);
            return 1;
        });
        when(sampleMapper.selectVoById(100L)).thenReturn(new RiskSampleVo());
    }

    @Test
    @DisplayName("已发布Y定义驱动观察期和表现期，初始化标签与样本同事务编排")
    void shouldDeriveObservationAndPerformanceWindows() {
        RiskSampleBo bo = bo("N");
        LocalDateTime observation = LocalDateTime.of(2026, 1, 31, 10, 0);
        bo.setObservationTime(observation);

        service.register(bo);
        ArgumentCaptor<RiskSample> captor = ArgumentCaptor.forClass(RiskSample.class);
        verify(sampleMapper).insert(captor.capture());
        RiskSample saved = captor.getValue();

        assertAll(
            () -> assertEquals(observation.minusDays(30), saved.getObservationStartTime()),
            () -> assertEquals(observation, saved.getObservationEndTime()),
            () -> assertEquals(observation, saved.getPerformanceStartTime()),
            () -> assertEquals(observation.plusDays(90), saved.getPerformanceEndTime()),
            () -> assertEquals("ACTIVE", saved.getSampleStatus()),
            () -> assertEquals("N", saved.getRejectFlag())
        );
        verify(labelService).initialize(any(), any());
    }

    @Test
    @DisplayName("拒绝推断样本保留独立口径和权重，不关联虚构借据")
    void shouldRegisterRejectedSampleWithIndependentMethod() {
        RiskSampleBo bo = bo("Y");
        bo.setRejectInferenceMethod("APPROVED_PARCELING_V1");
        bo.setSampleWeight(new java.math.BigDecimal("0.35"));

        service.register(bo);
        ArgumentCaptor<RiskSample> captor = ArgumentCaptor.forClass(RiskSample.class);
        verify(sampleMapper).insert(captor.capture());

        assertAll(
            () -> assertEquals("REJECT_INFERENCE", captor.getValue().getSampleType()),
            () -> assertEquals("APPROVED_PARCELING_V1", captor.getValue().getRejectInferenceMethod()),
            () -> assertEquals(0, new java.math.BigDecimal("0.35").compareTo(captor.getValue().getSampleWeight()))
        );
    }

    @Test
    @DisplayName("样本查询实际应用时点校验和拒绝标志条件")
    void shouldApplyPointInTimeAndRejectFlagFilters() {
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), RiskSample.class);
        when(sampleMapper.selectVoPage(any(Page.class), any(LambdaQueryWrapper.class))).thenReturn(new Page<>());
        RiskSampleBo bo = new RiskSampleBo();
        bo.setPointInTimeStatus("FAILED");
        bo.setRejectFlag("Y");

        service.queryPageList(bo, new PageQuery());

        ArgumentCaptor<LambdaQueryWrapper<RiskSample>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(sampleMapper).selectVoPage(any(Page.class), captor.capture());
        String sql = captor.getValue().getSqlSegment();
        assertAll(
            () -> assertTrue(sql.contains("point_in_time_status")),
            () -> assertTrue(sql.contains("reject_flag"))
        );
    }

    private RiskSampleBo bo(String rejected) {
        RiskSampleBo bo = new RiskSampleBo();
        bo.setSampleNo("SAMPLE-" + rejected);
        bo.setCustomerId(88L);
        bo.setYDefId(30L);
        bo.setObservationTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        bo.setRejectFlag(rejected);
        bo.setPointInTimeStatus("PASSED");
        return bo;
    }
}
