package com.folypay.risk.job;

import cn.hutool.core.convert.Convert;
import com.aizuda.snailjob.client.job.core.annotation.JobExecutor;
import com.aizuda.snailjob.client.job.core.dto.JobArgs;
import com.aizuda.snailjob.model.dto.ExecuteResult;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.domain.RiskListProductDim;
import com.folypay.risk.service.RiskListDimensionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.util.ArrayList;
import java.util.List;

/**
 * SnailJob 名单机构/产品维表批量导入任务。
 */
@Component
@RequiredArgsConstructor
@JobExecutor(name = "riskListDimensionImportJob")
public class RiskListDimensionImportJob {

    private final RiskListDimensionService dimensionService;
    private final JsonMapper jsonMapper;

    public ExecuteResult jobExecute(JobArgs jobArgs) {
        try {
            String params = Convert.toStr(jobArgs.getJobParams());
            if (params == null || params.isBlank()) {
                return ExecuteResult.success("无维度导入数据");
            }
            JsonNode root = jsonMapper.readTree(params);
            List<RiskListInstitutionDim> institutions = rows(root, "institutions", RiskListInstitutionDim.class);
            List<RiskListProductDim> products = rows(root, "products", RiskListProductDim.class);
            int count = dimensionService.importInstitutions(institutions) + dimensionService.importProducts(products);
            return ExecuteResult.success("名单维度导入完成:" + count);
        } catch (RuntimeException exception) {
            return ExecuteResult.failure("名单维度导入失败: " + exception.getMessage());
        }
    }

    private <T> List<T> rows(JsonNode root, String field, Class<T> type) {
        List<T> result = new ArrayList<>();
        JsonNode array = root == null ? null : root.get(field);
        if (array == null || !array.isArray()) {
            return result;
        }
        for (JsonNode node : array) {
            result.add(jsonMapper.treeToValue(node, type));
        }
        return result;
    }
}
