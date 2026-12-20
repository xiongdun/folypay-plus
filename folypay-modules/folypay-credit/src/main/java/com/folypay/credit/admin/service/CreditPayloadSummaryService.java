package com.folypay.credit.admin.service;

import com.folypay.common.encrypt.utils.EncryptUtils;
import com.folypay.credit.admin.domain.vo.CreditPayloadSummaryVo;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

/**
 * 进件报文摘要提取器。任何异常均返回不可解析摘要，绝不降级为返回原始报文。
 */
@Service
@RequiredArgsConstructor
public class CreditPayloadSummaryService {

    private final JsonMapper jsonMapper;

    public CreditPayloadSummaryVo summarize(String payload) {
        CreditPayloadSummaryVo vo = new CreditPayloadSummaryVo();
        if (payload == null || payload.isBlank()) {
            vo.setMessage("原始报文为空");
            return vo;
        }
        vo.setSha256(EncryptUtils.encryptBySha256(payload));
        vo.setSizeBytes(payload.getBytes(StandardCharsets.UTF_8).length);
        try {
            JsonNode root = jsonMapper.readTree(payload);
            vo.setParsed(true);
            if (root != null && root.isObject()) {
                root.properties().forEach(entry ->
                    vo.getSections().add(section(entry.getKey(), entry.getValue())));
            } else {
                vo.getSections().add(section("root", root));
            }
        } catch (RuntimeException exception) {
            vo.setMessage("原始报文不是合法JSON，无法生成结构摘要");
        }
        return vo;
    }

    private CreditPayloadSummaryVo.Section section(String name, JsonNode node) {
        CreditPayloadSummaryVo.Section section = new CreditPayloadSummaryVo.Section();
        section.setName(name);
        if (node == null || node.isNull()) {
            section.setKind("NULL");
            return section;
        }
        if (node.isObject()) {
            section.setKind("OBJECT");
            section.setFieldCount(node.size());
            section.setFieldNames(propertyNames(node));
            return section;
        }
        if (node.isArray()) {
            section.setKind("ARRAY");
            section.setItemCount(node.size());
            if (node.size() > 0 && node.get(0) != null && node.get(0).isObject()) {
                section.setFieldNames(propertyNames(node.get(0)));
                section.setFieldCount(section.getFieldNames().size());
            }
            return section;
        }
        section.setKind("SCALAR");
        return section;
    }

    private List<String> propertyNames(JsonNode node) {
        List<String> names = new ArrayList<>();
        node.properties().forEach(entry -> names.add(entry.getKey()));
        return names;
    }
}
