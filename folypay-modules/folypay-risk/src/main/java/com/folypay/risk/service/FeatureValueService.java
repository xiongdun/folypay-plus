package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.risk.domain.RiskFeatureValue;
import com.folypay.risk.mapper.RiskFeatureValueMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 特征值快照幂等写入与时点查询服务。
 */
@Service
@RequiredArgsConstructor
public class FeatureValueService {

    private final RiskFeatureValueMapper featureValueMapper;

    /** 按 (变量版本, 主体, 观察时点) 幂等写入或更新快照。 */
    public RiskFeatureValue upsert(RiskFeatureValue value) {
        validate(value);
        RiskFeatureValue existing = featureValueMapper.selectUnique(value.getVariableCode(),
            value.getVariableVersion(), value.getSubjectType(), value.getSubjectHash(), value.getObservationTime());
        if (existing != null) {
            value.setValueId(existing.getValueId());
            value.setDelFlag(existing.getDelFlag() == null ? "0" : existing.getDelFlag());
            if (featureValueMapper.updateById(value) <= 0) {
                throw new ServiceException("特征值快照更新失败");
            }
            return featureValueMapper.selectUnique(value.getVariableCode(), value.getVariableVersion(),
                value.getSubjectType(), value.getSubjectHash(), value.getObservationTime());
        }
        if (StringUtils.isBlank(value.getDelFlag())) {
            value.setDelFlag("0");
        }
        try {
            if (featureValueMapper.insert(value) <= 0) {
                throw new ServiceException("特征值快照保存失败");
            }
            return value;
        } catch (DuplicateKeyException exception) {
            RiskFeatureValue concurrent = featureValueMapper.selectUnique(value.getVariableCode(),
                value.getVariableVersion(), value.getSubjectType(), value.getSubjectHash(), value.getObservationTime());
            if (concurrent != null) {
                value.setValueId(concurrent.getValueId());
                featureValueMapper.updateById(value);
                return value;
            }
            throw new ServiceException("特征值快照幂等键冲突", exception);
        }
    }

    /** 精确观察时点查询。 */
    public RiskFeatureValue queryExact(String variableCode, String variableVersion, String subjectType,
                                       String subjectHash, LocalDateTime observationTime) {
        return featureValueMapper.selectUnique(variableCode, variableVersion, subjectType, subjectHash,
            observationTime);
    }

    /** 时点查询：未来观察时点或未来可用时点的数据不可见。 */
    public RiskFeatureValue queryAsOf(String variableCode, String variableVersion, String subjectType,
                                      String subjectHash, LocalDateTime asOf) {
        if (StringUtils.isBlank(variableCode) || StringUtils.isBlank(variableVersion)
            || StringUtils.isBlank(subjectType) || StringUtils.isBlank(subjectHash) || asOf == null) {
            throw new ServiceException("特征值时点查询条件不完整");
        }
        List<RiskFeatureValue> candidates = featureValueMapper.selectAsOf(variableCode, variableVersion,
            subjectType, subjectHash, asOf);
        return candidates.isEmpty() ? null : candidates.getFirst();
    }

    private void validate(RiskFeatureValue value) {
        if (value == null || StringUtils.isBlank(value.getVariableCode())
            || StringUtils.isBlank(value.getVariableVersion()) || StringUtils.isBlank(value.getSubjectType())
            || StringUtils.isBlank(value.getSubjectHash()) || StringUtils.isBlank(value.getDataType())) {
            throw new ServiceException("特征值变量版本、主体和数据类型不能为空");
        }
        if (value.getObservationTime() == null || value.getAvailableTime() == null) {
            throw new ServiceException("特征值必须保留观察时点与可用时点");
        }
        if (value.getAvailableTime().isBefore(value.getObservationTime())) {
            throw new ServiceException("特征值可用时点不能早于观察时点");
        }
    }
}
