package com.folypay.risk.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.risk.domain.RiskMetricDefinition;
import com.folypay.risk.domain.bo.MetricDefinitionBo;
import com.folypay.risk.domain.vo.MetricDefinitionVo;
import com.folypay.risk.mapper.RiskMetricDefinitionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/** 指标定义与计算窗口版本化管理，旧版本保留只读供历史报表追溯。 */
@Service
@RequiredArgsConstructor
public class RiskMetricDefinitionService {

    private static final Set<String> WINDOW_TYPES = Set.of("DAY", "WEEK", "MONTH");

    private final RiskMetricDefinitionMapper definitionMapper;
    private final JsonMapper jsonMapper;

    /** 保存新版本指标定义，旧版本自动归档但不删除。 */
    @Transactional(rollbackFor = Exception.class)
    public MetricDefinitionVo createVersion(MetricDefinitionBo bo) {
        if (bo == null || StringUtils.isBlank(bo.getMetricCode()) || StringUtils.isBlank(bo.getMetricName())) {
            throw new ServiceException("指标编码和名称不能为空");
        }
        String code = bo.getMetricCode().trim();
        String definitionJson = StringUtils.blankToDefault(bo.getDefinitionJson(), "").trim();
        validateJsonObject(definitionJson);
        String windowType = StringUtils.blankToDefault(bo.getWindowType(), "DAY").trim().toUpperCase(Locale.ROOT);
        if (!WINDOW_TYPES.contains(windowType)) {
            throw new ServiceException("指标窗口类型仅支持DAY、WEEK或MONTH");
        }
        int windowDays = bo.getWindowDays() == null ? 30 : bo.getWindowDays();
        if (windowDays <= 0 || windowDays > 3650) {
            throw new ServiceException("指标计算窗口天数必须在1到3650之间");
        }
        RiskMetricDefinition latest = definitionMapper.selectLatestByCode(code);
        int version = bo.getVersionNo() == null ? (latest == null ? 1 : latest.getVersionNo() + 1)
            : bo.getVersionNo();
        if (version <= 0 || definitionMapper.selectByCodeAndVersion(code, version) != null) {
            throw new ServiceException("指标定义版本已存在或版本号非法: " + code + "/" + version);
        }
        List<RiskMetricDefinition> actives = definitionMapper.selectList(Wrappers.<RiskMetricDefinition>lambdaQuery()
            .eq(RiskMetricDefinition::getMetricCode, code)
            .eq(RiskMetricDefinition::getStatus, "ACTIVE"));
        if (actives != null) {
            for (RiskMetricDefinition active : actives) {
                active.setStatus("ARCHIVED");
                definitionMapper.updateById(active);
            }
        }
        RiskMetricDefinition entity = new RiskMetricDefinition();
        entity.setDefinitionId(IdWorker.getId());
        entity.setMetricCode(code);
        entity.setMetricName(bo.getMetricName().trim());
        entity.setVersionNo(version);
        entity.setWindowType(windowType);
        entity.setWindowDays(windowDays);
        entity.setDefinitionJson(definitionJson);
        entity.setDefinitionHash(EncryptUtils.encryptBySha256(code + "|" + windowType + "|" + windowDays + "|"
            + definitionJson));
        entity.setDataSource(StringUtils.blankToDefault(bo.getDataSource(), "RISK_DECISION"));
        entity.setStatus("ACTIVE");
        entity.setEffectiveTime(bo.getEffectiveTime() == null ? LocalDateTime.now() : bo.getEffectiveTime());
        entity.setChangeNote(StringUtils.blankToDefault(bo.getChangeNote(), ""));
        entity.setDelFlag("0");
        if (definitionMapper.insert(entity) <= 0) {
            throw new ServiceException("指标定义保存失败");
        }
        return toVo(entity);
    }

    /** 查询某指标全部历史版本。 */
    public List<MetricDefinitionVo> listVersions(String metricCode) {
        if (StringUtils.isBlank(metricCode)) {
            throw new ServiceException("指标编码不能为空");
        }
        List<RiskMetricDefinition> versions = definitionMapper.selectByCode(metricCode.trim());
        List<MetricDefinitionVo> result = new ArrayList<>();
        if (versions != null) {
            for (RiskMetricDefinition version : versions) {
                result.add(toVo(version));
            }
        }
        return result;
    }

    /** 查询某指标当前生效版本。 */
    public MetricDefinitionVo latest(String metricCode) {
        if (StringUtils.isBlank(metricCode)) {
            throw new ServiceException("指标编码不能为空");
        }
        RiskMetricDefinition latest = definitionMapper.selectLatestByCode(metricCode.trim());
        return latest == null ? null : toVo(latest);
    }

    /** 查询全部指标的最新版本。 */
    public List<MetricDefinitionVo> listLatest() {
        List<RiskMetricDefinition> all = definitionMapper.selectList(Wrappers.<RiskMetricDefinition>lambdaQuery()
            .orderByAsc(RiskMetricDefinition::getMetricCode)
            .orderByDesc(RiskMetricDefinition::getVersionNo));
        Map<String, RiskMetricDefinition> latestByCode = new LinkedHashMap<>();
        if (all != null) {
            for (RiskMetricDefinition definition : all) {
                latestByCode.putIfAbsent(definition.getMetricCode(), definition);
            }
        }
        List<MetricDefinitionVo> result = new ArrayList<>();
        for (RiskMetricDefinition definition : latestByCode.values()) {
            result.add(toVo(definition));
        }
        return result;
    }

    private void validateJsonObject(String json) {
        if (StringUtils.isBlank(json)) {
            throw new ServiceException("指标业务定义不能为空");
        }
        try {
            var node = jsonMapper.readTree(json);
            if (node == null || !node.isObject()) {
                throw new ServiceException("指标业务定义必须为JSON对象");
            }
        } catch (ServiceException exception) {
            throw exception;
        } catch (RuntimeException exception) {
            throw new ServiceException("指标业务定义JSON格式错误");
        }
    }

    private MetricDefinitionVo toVo(RiskMetricDefinition entity) {
        MetricDefinitionVo vo = new MetricDefinitionVo();
        vo.setDefinitionId(entity.getDefinitionId());
        vo.setMetricCode(entity.getMetricCode());
        vo.setMetricName(entity.getMetricName());
        vo.setVersionNo(entity.getVersionNo());
        vo.setWindowType(entity.getWindowType());
        vo.setWindowDays(entity.getWindowDays());
        vo.setDefinitionJson(entity.getDefinitionJson());
        vo.setDefinitionHash(entity.getDefinitionHash());
        vo.setDataSource(entity.getDataSource());
        vo.setStatus(entity.getStatus());
        vo.setEffectiveTime(entity.getEffectiveTime());
        vo.setChangeNote(entity.getChangeNote());
        vo.setCreateTime(entity.getCreateTime());
        return vo;
    }
}
