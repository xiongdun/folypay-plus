package com.folypay.risk.service;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.core.model.OnlineModelArtifact;
import com.folypay.risk.domain.bo.RiskModelVersionBo;
import com.folypay.risk.domain.vo.RiskModelVersionVo;

import java.util.Collection;
import java.util.List;

/** 风险模型版本、部署门禁和退役服务。 */
public interface IRiskModelVersionService {
    /** 查询版本详情。 */ RiskModelVersionVo queryById(Long modelVersionId);
    /** 分页查询版本。 */ PageResult<RiskModelVersionVo> queryPageList(RiskModelVersionBo bo, PageQuery pageQuery);
    /** 查询版本列表。 */ List<RiskModelVersionVo> queryList(RiskModelVersionBo bo);
    /** 查询模型全部历史版本。 */ List<RiskModelVersionVo> queryByModelId(Long modelId);
    /** 登记独立模型版本及制品哈希。 */ RiskModelVersionVo createNewVersion(RiskModelVersionBo bo);
    /** 修改尚无验证记录的草稿版本。 */ Boolean updateByBo(RiskModelVersionBo bo);
    /** 独立验证及制品门禁通过后批准。 */ RiskModelVersionVo approve(Long modelVersionId, Long approverId, String opinion, String artifactContent);
    /** 驳回版本并保留审批人与原因。 */ RiskModelVersionVo reject(Long modelVersionId, Long approverId, String opinion);
    /** 将已批准但未部署的版本标记为备用版本。 */ RiskModelVersionVo standby(Long modelVersionId, Long operatorId, String reason);
    /** 将已批准版本部署为冠军。 */ RiskModelVersionVo deploy(Long modelVersionId);
    /** 从登记内容在线加载已批准版本。 */ OnlineModelArtifact loadOnline(Long modelVersionId);
    /** 在线加载，拒绝未批准、退役或制品被篡改的版本。 */ OnlineModelArtifact loadOnline(Long modelVersionId, String artifactContent);
    /** 经独立权限授权后退役，保留全部历史证据。 */ RiskModelVersionVo retire(Long modelVersionId, Long operatorId, String reason);
    /** 历史版本不允许删除。 */ Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
