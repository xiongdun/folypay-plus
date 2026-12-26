package com.folypay.risk.service;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskSample;
import com.folypay.risk.domain.RiskSampleLabel;
import com.folypay.risk.domain.RiskYDef;
import com.folypay.risk.domain.bo.RiskSampleLabelBo;
import com.folypay.risk.domain.vo.RiskSampleLabelVo;
import com.folypay.risk.mapper.RiskSampleLabelMapper;
import com.folypay.risk.mapper.RiskSampleMapper;
import com.folypay.risk.mapper.RiskYDefMapper;
import com.folypay.risk.service.impl.RiskSampleLabelServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.context.support.StaticApplicationContext;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("样本表现期、成熟、失效和拒绝推断标签")
class RiskSampleLabelServiceImplTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 5, 1, 0, 0);
    private final RiskSampleLabelMapper labelMapper = mock(RiskSampleLabelMapper.class);
    private final RiskSampleMapper sampleMapper = mock(RiskSampleMapper.class);
    private final RiskYDefMapper yDefMapper = mock(RiskYDefMapper.class);
    private final RiskSampleLabelServiceImpl service = new RiskSampleLabelServiceImpl(labelMapper, sampleMapper, yDefMapper);

    @BeforeEach
    void setUp() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    @DisplayName("未到期标签不由成熟任务处理")
    void shouldKeepImmatureLabelBeforePerformanceEnd() {
        when(labelMapper.selectList(any())).thenReturn(List.of());

        int matured = service.matureDue(NOW);

        assertEquals(0, matured);
        verify(labelMapper, never()).updateById(any(RiskSampleLabel.class));
    }

    @Test
    @DisplayName("到期真实标签成熟，失效样本跳过，独立拒绝推断只按自身口径成熟")
    void shouldMatureOnlyEligibleLatestLabels() {
        RiskSampleLabel good = label(1L, 1L, 1, "GOOD", "IMMATURE", "N");
        RiskSampleLabel invalid = label(2L, 2L, 1, "BAD", "IMMATURE", "N");
        RiskSampleLabel rejectedInference = label(3L, 3L, 2, "REJECT_INFERENCE", "IMMATURE", "Y");
        when(labelMapper.selectList(any())).thenReturn(List.of(good, invalid, rejectedInference),
            List.of(good), List.of(rejectedInference));
        when(sampleMapper.selectById(1L)).thenReturn(sample(1L, "ACTIVE", "N", "PASSED"));
        when(sampleMapper.selectById(2L)).thenReturn(sample(2L, "INVALID", "N", "PASSED"));
        when(sampleMapper.selectById(3L)).thenReturn(sample(3L, "ACTIVE", "Y", "PASSED"));
        when(labelMapper.updateById(any(RiskSampleLabel.class))).thenReturn(1);

        int matured = service.matureDue(NOW);

        assertAll(
            () -> assertEquals(2, matured),
            () -> assertEquals("MATURE", good.getLabelStatus()),
            () -> assertEquals(good.getPerformanceEndTime(), good.getMatureTime()),
            () -> assertEquals("IMMATURE", invalid.getLabelStatus()),
            () -> assertEquals("MATURE", rejectedInference.getLabelStatus()),
            () -> assertEquals("Y", rejectedInference.getRejectInferenceFlag())
        );
    }

    @Test
    @DisplayName("被拒绝申请不得擅自追加GOOD或BAD标签")
    void shouldRejectRealLabelForRejectedSample() {
        when(sampleMapper.selectById(3L)).thenReturn(sample(3L, "ACTIVE", "Y", "PASSED"));
        when(yDefMapper.selectById(30L)).thenReturn(yDef());

        ServiceException exception = assertThrows(ServiceException.class,
            () -> service.append(labelBo(3L, "BAD")));

        assertEquals(true, exception.getMessage().contains("不得擅自"));
        verify(labelMapper, never()).insert(any(RiskSampleLabel.class));
    }

    @Test
    @DisplayName("拒绝样本可追加FRAUD标签但保持拒绝标志且不产生GOOD标签")
    void shouldAppendFraudLabelForRejectedSample() {
        when(sampleMapper.selectById(3L)).thenReturn(sample(3L, "ACTIVE", "Y", "PASSED"));
        when(yDefMapper.selectById(30L)).thenReturn(yDef());
        when(labelMapper.selectList(any())).thenReturn(List.of());
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskSampleLabel.class).setLabelId(3003L);
            return 1;
        });

        RiskSampleLabelVo result = service.append(labelBo(3L, "FRAUD"));

        assertAll(
            () -> assertEquals("FRAUD", result.getLabelType()),
            () -> assertEquals("MATURE", result.getLabelStatus()),
            () -> assertEquals("N", result.getRejectInferenceFlag()),
            () -> assertEquals("Y", sample(3L, "ACTIVE", "Y", "PASSED").getRejectFlag())
        );
    }

    @Test
    @DisplayName("登记独立拒绝推断口径后可追加带标志的IMMATURE标签版本")
    void shouldAppendIndependentRejectInferenceLabel() {
        RiskSample rejected = sample(3L, "ACTIVE", "Y", "PASSED");
        rejected.setRejectInferenceMethod("APPROVED_PARCELING_V1");
        RiskSampleLabel initial = label(3L, 3L, 1, "NOT_APPLICABLE", "NOT_APPLICABLE", "N");
        when(sampleMapper.selectById(3L)).thenReturn(rejected);
        when(yDefMapper.selectById(30L)).thenReturn(yDef());
        when(labelMapper.selectList(any())).thenReturn(List.of(initial));
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, RiskSampleLabel.class).setLabelId(3002L);
            return 1;
        });

        RiskSampleLabelVo result = service.append(labelBo(3L, "REJECT_INFERENCE"));

        assertAll(
            () -> assertEquals(2, result.getLabelVersion()),
            () -> assertEquals("IMMATURE", result.getLabelStatus()),
            () -> assertEquals("Y", result.getRejectInferenceFlag()),
            () -> assertEquals("REJECT_INFERENCE", result.getLabelType())
        );
    }

    @Test
    @DisplayName("失效通过追加新版本完成，原成熟标签保持可查")
    void shouldAppendInvalidLabelWithoutOverwritingHistory() {
        RiskSampleLabel mature = label(1L, 1L, 2, "GOOD", "MATURE", "N");
        when(labelMapper.selectList(any())).thenReturn(List.of(mature));
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);

        int invalidated = service.invalidateForSample(1L, "时点快照后续被证实不可用");
        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());

        assertAll(
            () -> assertEquals(1, invalidated),
            () -> assertEquals("MATURE", mature.getLabelStatus()),
            () -> assertEquals(3, captor.getValue().getLabelVersion()),
            () -> assertEquals("INVALID", captor.getValue().getLabelStatus()),
            () -> assertEquals("时点快照后续被证实不可用", captor.getValue().getInvalidateReason())
        );
    }

    @Test
    @DisplayName("无贷后表现的拒绝样本初始化为NOT_APPLICABLE而非GOOD或BAD")
    void shouldInitializeRejectedSampleAsNotApplicable() {
        RiskSample rejected = sample(3L, "ACTIVE", "Y", "PASSED");
        when(labelMapper.insert(any(RiskSampleLabel.class))).thenReturn(1);

        service.initialize(rejected, yDef());
        ArgumentCaptor<RiskSampleLabel> captor = ArgumentCaptor.forClass(RiskSampleLabel.class);
        verify(labelMapper).insert(captor.capture());

        assertAll(
            () -> assertEquals("NOT_APPLICABLE", captor.getValue().getLabelType()),
            () -> assertEquals("NOT_APPLICABLE", captor.getValue().getLabelStatus()),
            () -> assertEquals("N", captor.getValue().getRejectInferenceFlag())
        );
    }

    private RiskSampleLabelBo labelBo(Long sampleId, String type) {
        RiskSampleLabelBo bo = new RiskSampleLabelBo();
        bo.setSampleId(sampleId);
        bo.setYDefId(30L);
        bo.setLabelType(type);
        bo.setLabelValue(type);
        return bo;
    }

    private RiskSampleLabel label(Long labelId, Long sampleId, int version, String type, String status,
                                  String rejectInference) {
        RiskSampleLabel label = new RiskSampleLabel();
        label.setLabelId(labelId);
        label.setSampleId(sampleId);
        label.setYDefId(30L);
        label.setYCode("DPD30");
        label.setYVersion("V1");
        label.setLabelVersion(version);
        label.setLabelType(type);
        label.setLabelStatus(status);
        label.setObservationTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        label.setPerformanceStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        label.setPerformanceEndTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        label.setRejectInferenceFlag(rejectInference);
        return label;
    }

    private RiskSample sample(Long id, String status, String rejected, String pointInTime) {
        RiskSample sample = new RiskSample();
        sample.setSampleId(id);
        sample.setSampleStatus(status);
        sample.setRejectFlag(rejected);
        sample.setPointInTimeStatus(pointInTime);
        sample.setObservationTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        sample.setPerformanceStartTime(LocalDateTime.of(2026, 1, 1, 0, 0));
        sample.setPerformanceEndTime(LocalDateTime.of(2026, 4, 1, 0, 0));
        return sample;
    }

    private RiskYDef yDef() {
        RiskYDef yDef = new RiskYDef();
        yDef.setYDefId(30L);
        yDef.setYCode("DPD30");
        yDef.setVersionNo("V1");
        yDef.setYStatus("PUBLISHED");
        return yDef;
    }
}
