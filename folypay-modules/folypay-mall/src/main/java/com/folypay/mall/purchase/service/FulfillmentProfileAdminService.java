package com.folypay.mall.purchase.service;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.core.MallTime;
import com.folypay.mall.purchase.domain.MallFulfillmentProfile;
import com.folypay.mall.purchase.mapper.MallFulfillmentProfileMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Objects;

/** 履约配置版本管理：新版本先禁用，规则完整后才允许启用。 */
@Service
@RequiredArgsConstructor
public class FulfillmentProfileAdminService {

    private final MallFulfillmentProfileMapper profileMapper;
    private final PurchaseFulfillmentService fulfillmentService;

    public List<MallFulfillmentProfile> list() {
        return profileMapper.lambda().orderByDesc(MallFulfillmentProfile::getProfileCode, MallFulfillmentProfile::getVersion).list();
    }

    @Transactional(rollbackFor = Exception.class)
    public MallFulfillmentProfile createVersion(MallFulfillmentProfile input) {
        if (input == null || input.getProfileCode() == null || input.getProfileCode().isBlank()
            || input.getProfileType() == null || input.getScopeType() == null
            || input.getRequirementsJson() == null) {
            throw new ServiceException("履约配置编码、类型、范围和材料清单不能为空");
        }
        if (!List.of("STANDARD", "VEHICLE").contains(input.getProfileType())
            || !List.of("DEFAULT", "CATEGORY", "GOODS").contains(input.getScopeType())
            || (!"DEFAULT".equals(input.getScopeType()) && input.getScopeId() == null)) {
            throw new ServiceException("履约配置类型或范围不合法");
        }
        Integer max = profileMapper.lambda().eq(MallFulfillmentProfile::getProfileCode, input.getProfileCode())
            .orderByDesc(MallFulfillmentProfile::getVersion).list().stream()
            .map(MallFulfillmentProfile::getVersion).filter(Objects::nonNull).max(Integer::compare).orElse(0);
        MallFulfillmentProfile p = new MallFulfillmentProfile();
        p.setProfileId(IdWorker.getId());
        p.setProfileCode(input.getProfileCode().trim());
        p.setProfileType(input.getProfileType());
        p.setScopeType(input.getScopeType());
        p.setScopeId("DEFAULT".equals(input.getScopeType()) ? null : input.getScopeId());
        p.setVersion(max + 1);
        p.setStatus("DISABLE");
        p.setRequirementsJson(input.getRequirementsJson());
        p.setCreateTime(MallTime.now());
        profileMapper.insert(p);
        return profileMapper.selectById(p.getProfileId());
    }

    @Transactional(rollbackFor = Exception.class)
    public MallFulfillmentProfile enable(Long profileId) {
        MallFulfillmentProfile p = profileMapper.selectById(profileId);
        if (p == null) throw new ServiceException("履约配置不存在");
        fulfillmentService.validateProfileDefinition(p);
        if ("ENABLE".equals(p.getStatus())) return p;
        if (profileMapper.update(null, Wrappers.<MallFulfillmentProfile>lambdaUpdate()
            .set(MallFulfillmentProfile::getStatus, "ENABLE")
            .set(MallFulfillmentProfile::getUpdateTime, MallTime.now())
            .eq(MallFulfillmentProfile::getProfileId, profileId)) != 1) {
            throw new ServiceException("履约配置启用失败");
        }
        return profileMapper.selectById(profileId);
    }

    public MallFulfillmentProfile disable(Long profileId) {
        MallFulfillmentProfile p = profileMapper.selectById(profileId);
        if (p == null) throw new ServiceException("履约配置不存在");
        profileMapper.update(null, Wrappers.<MallFulfillmentProfile>lambdaUpdate()
            .set(MallFulfillmentProfile::getStatus, "DISABLE")
            .set(MallFulfillmentProfile::getUpdateTime, MallTime.now())
            .eq(MallFulfillmentProfile::getProfileId, profileId));
        return profileMapper.selectById(profileId);
    }
}
