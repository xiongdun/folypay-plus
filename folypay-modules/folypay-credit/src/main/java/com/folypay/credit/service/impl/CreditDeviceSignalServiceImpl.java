package com.folypay.credit.service.impl;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.DesensitizedUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.config.properties.CreditDeviceProperties;
import com.folypay.credit.domain.CreditApply;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.CustomerInfo;
import com.folypay.credit.domain.vo.CreditDeviceViewVo;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
import com.folypay.credit.mapper.CustomerInfoMapper;
import com.folypay.credit.service.ICreditDeviceSignalService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 设备指纹与环境信号服务实现：稳定标识哈希存储、同申请同设备去重、
 * 缺失原因记录、风险摘要与脱敏展示。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
@RequiredArgsConstructor
@Service
public class CreditDeviceSignalServiceImpl implements ICreditDeviceSignalService {

    private static final String MISSING_IDENTIFIER = "DEVICE_ID_MISSING";

    private static final String UNSUPPORTED_VERSION = "CAPTURE_VERSION_UNSUPPORTED";

    private final CreditApplyMapper applyMapper;
    private final CreditCustomerDeviceMapper deviceMapper;
    private final CustomerInfoMapper customerInfoMapper;
    private final CreditDeviceProperties deviceProperties;
    private final JsonMapper jsonMapper;

    @Override
    public boolean isEnabled() {
        return deviceProperties.isEnabled();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditCustomerDevice receive(String applyNo, DeviceInfo info) {
        if (StringUtils.isBlank(applyNo)) {
            throw new ServiceException("授信申请编号不能为空");
        }
        CreditApply apply = applyMapper.selectByApplyNo(applyNo);
        if (apply == null) {
            throw new ServiceException("授信申请不存在:" + applyNo);
        }
        return receive(apply.getApplyId(), apply.getCustomerId(), null, info);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public CreditCustomerDevice receive(Long applyId, Long customerId, CustomerBasicInfo basic, DeviceInfo info) {
        if (!deviceProperties.isEnabled()) {
            throw new ServiceException("设备指纹采集未开启");
        }
        if (applyId == null || customerId == null) {
            throw new ServiceException("设备信号缺少授信申请或客户信息");
        }
        if (info == null) {
            throw new ServiceException("设备信号不能为空");
        }
        if (StringUtils.isBlank(deviceProperties.getHashKey())) {
            throw new ServiceException("未配置设备标识哈希密钥");
        }
        String identifier = firstIdentifier(info);
        String missingReason = resolveMissingReason(identifier, info.getCaptureVersion());
        String deviceHash = StringUtils.isBlank(missingReason)
            ? hashIdentifier(identifier, deviceProperties.getHashKey()) : "";
        DeviceSignals signals = DeviceSignals.from(info);
        String riskSummary = buildRiskSummary(signals, info, missingReason, deviceHash);

        CreditCustomerDevice entity = buildEntity(applyId, customerId, basic, info, signals,
            deviceHash, missingReason, riskSummary);
        CreditCustomerDevice existing = findExisting(applyId, deviceHash, info.getDeviceId());
        if (existing != null) {
            entity.setId(existing.getId());
            entity.setDelFlag(existing.getDelFlag());
            if (deviceMapper.updateById(entity) <= 0) {
                throw new ServiceException("设备信号更新失败");
            }
            return entity;
        }
        entity.setDelFlag("0");
        if (deviceMapper.insert(entity) <= 0) {
            throw new ServiceException("设备信号保存失败");
        }
        return entity;
    }

    @Override
    public List<CreditDeviceViewVo> queryByApplyNo(String applyNo) {
        if (StringUtils.isBlank(applyNo)) {
            throw new ServiceException("授信申请编号不能为空");
        }
        CreditApply apply = applyMapper.selectByApplyNo(applyNo);
        if (apply == null) {
            throw new ServiceException("授信申请不存在:" + applyNo);
        }
        List<CreditCustomerDevice> devices = deviceMapper.selectByApplyId(apply.getApplyId());
        List<CreditDeviceViewVo> views = new ArrayList<>();
        if (devices != null) {
            for (CreditCustomerDevice device : devices) {
                views.add(toView(device));
            }
        }
        return views;
    }

    private CreditCustomerDevice findExisting(Long applyId, String deviceHash, String rawDeviceId) {
        List<CreditCustomerDevice> rows = deviceMapper.selectByApplyId(applyId);
        if (rows == null) {
            return null;
        }
        for (CreditCustomerDevice row : rows) {
            if (StringUtils.isNotBlank(deviceHash)) {
                if (deviceHash.equals(row.getDeviceHash())) {
                    return row;
                }
            } else if (StringUtils.isBlank(row.getDeviceHash())
                && StringUtils.blankToDefault(row.getDeviceId(), "").equals(StringUtils.blankToDefault(rawDeviceId, ""))) {
                return row;
            }
        }
        return null;
    }

    private CreditCustomerDevice buildEntity(Long applyId, Long customerId, CustomerBasicInfo basic,
                                             DeviceInfo info, DeviceSignals signals, String deviceHash,
                                             String missingReason, String riskSummary) {
        CreditCustomerDevice entity = new CreditCustomerDevice();
        entity.setApplyId(applyId);
        entity.setCustomerId(customerId);
        CustomerBasicInfo profile = basic;
        if (profile == null) {
            CustomerInfo customer = customerInfoMapper.selectById(customerId);
            if (customer != null) {
                profile = new CustomerBasicInfo();
                profile.setDocumentType(customer.getDocumentType());
                profile.setDocumentNumber(customer.getDocumentNumber());
                profile.setCustomerName(customer.getCustomerName());
            }
        }
        if (profile != null) {
            entity.setDocumentType(profile.getDocumentType());
            entity.setDocumentNumber(profile.getDocumentNumber());
            entity.setCustomerName(profile.getCustomerName());
        }
        entity.setDeviceId(info.getDeviceId());
        entity.setBrand(info.getBrand());
        entity.setModel(info.getModel());
        entity.setOs(info.getOs());
        entity.setOsVersion(info.getOsVersion());
        entity.setImei(info.getImei());
        entity.setIdfa(info.getIdfa());
        entity.setGaid(info.getGaid());
        entity.setIp(info.getIp());
        entity.setLongitude(info.getLongitude());
        entity.setLatitude(info.getLatitude());
        entity.setSimOperator(info.getSimOperator());
        entity.setAppVersion(info.getAppVersion());
        // 显式写入空串，避免数据库默认值把未知环境信号伪装成已知的否/一致
        entity.setRooted(flagOrUnknown(info.getRooted()));
        entity.setEmulator(flagOrUnknown(info.getEmulator()));
        entity.setNetworkType(info.getNetworkType());
        entity.setDeviceHash(deviceHash);
        entity.setProxyFlag(flagOrUnknown(info.getProxy()));
        entity.setSensorConsistent(sensorFlagOrUnknown(info.getSensorConsistent()));
        entity.setCaptureVersion(StringUtils.blankToDefault(info.getCaptureVersion(),
            StringUtils.blankToDefault(deviceProperties.getProvider(), "")));
        entity.setDeviceRiskSummary(riskSummary);
        entity.setMissingReason(missingReason);
        return entity;
    }

    private String buildRiskSummary(DeviceSignals signals, DeviceInfo info, String missingReason,
                                    String deviceHash) {
        Map<String, Object> summary = new LinkedHashMap<>();
        summary.put("riskLevel", riskLevel(signals, missingReason));
        if (signals.anyKnown() || Boolean.TRUE.equals(signals.highRisk())) {
            summary.put("highRisk", signals.highRisk());
        }
        if (signals.rooted != null) {
            summary.put("rooted", signals.rooted);
        }
        if (signals.emulator != null) {
            summary.put("emulator", signals.emulator);
        }
        if (signals.tampered != null) {
            summary.put("tampered", signals.tampered);
        }
        if (signals.hook != null) {
            summary.put("hook", signals.hook);
        }
        if (signals.proxy != null) {
            summary.put("proxy", signals.proxy);
        }
        if (signals.sensorConsistent != null) {
            summary.put("sensorConsistent", signals.sensorConsistent);
        }
        summary.put("captureVersion", StringUtils.blankToDefault(info.getCaptureVersion(),
            StringUtils.blankToDefault(deviceProperties.getProvider(), "")));
        summary.put("captureSource", StringUtils.blankToDefault(info.getCaptureSource(),
            StringUtils.blankToDefault(deviceProperties.getProvider(), "")));
        summary.put("appVersion", StringUtils.blankToDefault(info.getAppVersion(), ""));
        summary.put("installTime", info.getInstallTime() == null ? "" : info.getInstallTime().toString());
        summary.put("lastActiveTime", info.getLastActiveTime() == null ? "" : info.getLastActiveTime().toString());
        summary.put("hashKeyVersion", StringUtils.blankToDefault(deviceProperties.getHashKeyVersion(), ""));
        summary.put("hasDeviceHash", StringUtils.isNotBlank(deviceHash));
        summary.put("missingReason", StringUtils.blankToDefault(missingReason, ""));
        summary.put("evaluatedAt", LocalDateTime.now().toString());
        return jsonMapper.writeValueAsString(summary);
    }

    private String riskLevel(DeviceSignals signals, String missingReason) {
        if (Boolean.TRUE.equals(signals.highRisk())) {
            return "HIGH";
        }
        if (StringUtils.isNotBlank(missingReason)) {
            return "MEDIUM";
        }
        return signals.anyKnown() ? "LOW" : "UNKNOWN";
    }

    private String resolveMissingReason(String identifier, String captureVersion) {
        if (StringUtils.isBlank(identifier)) {
            return MISSING_IDENTIFIER;
        }
        if (!isVersionSupported(captureVersion)) {
            return UNSUPPORTED_VERSION;
        }
        return "";
    }

    private boolean isVersionSupported(String actual) {
        String required = deviceProperties.getRequiredSdkVersion();
        if (StringUtils.isBlank(required)) {
            return true;
        }
        if (StringUtils.isBlank(actual)) {
            return false;
        }
        int[] expected = versionParts(required);
        int[] current = versionParts(actual);
        int length = Math.max(expected.length, current.length);
        for (int index = 0; index < length; index++) {
            int left = index < expected.length ? expected[index] : 0;
            int right = index < current.length ? current[index] : 0;
            if (right != left) {
                return right > left;
            }
        }
        return true;
    }

    private int[] versionParts(String version) {
        String normalized = version.trim();
        if (normalized.startsWith("v") || normalized.startsWith("V")) {
            normalized = normalized.substring(1);
        }
        String[] parts = normalized.split("[.\\-_+]");
        int[] result = new int[parts.length];
        for (int index = 0; index < parts.length; index++) {
            try {
                result[index] = Integer.parseInt(parts[index].replaceAll("[^0-9]", ""));
            } catch (NumberFormatException exception) {
                result[index] = 0;
            }
        }
        return result;
    }

    private String firstIdentifier(DeviceInfo info) {
        for (String value : List.of(
            StringUtils.blankToDefault(info.getDeviceId(), ""),
            StringUtils.blankToDefault(info.getIdfa(), ""),
            StringUtils.blankToDefault(info.getGaid(), ""),
            StringUtils.blankToDefault(info.getImei(), ""))) {
            if (StringUtils.isNotBlank(value)) {
                return value.trim();
            }
        }
        return "";
    }

    private String hashIdentifier(String identifier, String hashKey) {
        HMac mac = new HMac(HmacAlgorithm.HmacSHA256, hashKey.getBytes(StandardCharsets.UTF_8));
        return mac.digestHex(identifier);
    }

    private CreditDeviceViewVo toView(CreditCustomerDevice device) {
        CreditDeviceViewVo view = new CreditDeviceViewVo();
        view.setDeviceRecordId(device.getId());
        view.setApplyId(device.getApplyId());
        view.setCustomerId(device.getCustomerId());
        view.setDeviceHashMasked(StringUtils.isBlank(device.getDeviceHash())
            ? "" : DesensitizedUtils.maskHighSecurity(device.getDeviceHash(), 4, 4));
        view.setDeviceIdMasked(StringUtils.isBlank(device.getDeviceId())
            ? "" : DesensitizedUtils.maskHighSecurity(device.getDeviceId(), 2, 2));
        view.setIpMasked(StringUtils.isBlank(device.getIp())
            ? "" : DesensitizedUtils.ipv4(device.getIp()));
        view.setBrand(device.getBrand());
        view.setModel(device.getModel());
        view.setOs(device.getOs());
        view.setOsVersion(device.getOsVersion());
        view.setAppVersion(device.getAppVersion());
        view.setRooted(device.getRooted());
        view.setEmulator(device.getEmulator());
        view.setProxyFlag(device.getProxyFlag());
        view.setSensorConsistent(device.getSensorConsistent());
        view.setCaptureVersion(device.getCaptureVersion());
        view.setMissingReason(device.getMissingReason());
        view.setRequireRecapture(StringUtils.isNotBlank(device.getMissingReason())
            && deviceProperties.isRequireRecaptureOnMissing());
        view.setDeviceRiskSummary(device.getDeviceRiskSummary());
        Map<String, Object> summary = parseSummary(device.getDeviceRiskSummary());
        view.setRiskLevel(summary.get("riskLevel") == null ? "UNKNOWN" : String.valueOf(summary.get("riskLevel")));
        view.setHighRisk(Boolean.TRUE.equals(summary.get("highRisk"))
            || "1".equals(device.getRooted()) || "1".equals(device.getEmulator()) || "1".equals(device.getProxyFlag())
            || "N".equals(device.getSensorConsistent()));
        view.setCreateTime(device.getCreateTime());
        view.setUpdateTime(device.getUpdateTime());
        return view;
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> parseSummary(String summary) {
        if (StringUtils.isBlank(summary)) {
            return Map.of();
        }
        try {
            Map<String, Object> parsed = jsonMapper.readValue(summary, Map.class);
            return parsed == null ? Map.of() : parsed;
        } catch (RuntimeException exception) {
            return Map.of();
        }
    }

    private String flagOrUnknown(Boolean value) {
        if (value == null) {
            return "";
        }
        return value ? "1" : "0";
    }

    private String sensorFlagOrUnknown(Boolean value) {
        if (value == null) {
            return "";
        }
        return value ? "Y" : "N";
    }

    private record DeviceSignals(Boolean rooted, Boolean emulator, Boolean tampered, Boolean hook,
                                 Boolean proxy, Boolean sensorConsistent) {

        static DeviceSignals from(DeviceInfo info) {
            return new DeviceSignals(info.getRooted(), info.getEmulator(), info.getTampered(),
                info.getHook(), info.getProxy(), info.getSensorConsistent());
        }

        boolean anyKnown() {
            return rooted != null || emulator != null || tampered != null || hook != null
                || proxy != null || sensorConsistent != null;
        }

        boolean highRisk() {
            return Boolean.TRUE.equals(rooted) || Boolean.TRUE.equals(emulator) || Boolean.TRUE.equals(tampered)
                || Boolean.TRUE.equals(hook) || Boolean.TRUE.equals(proxy)
                || Boolean.FALSE.equals(sensorConsistent);
        }
    }
}
