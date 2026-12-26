package com.folypay.risk.domain.bo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 变量目录检索条件。
 */
@Data
public class RiskVariableCatalogQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 关键字，匹配变量编码、名称、口径、来源和标签 */
    private String keyword;
    /** 名称关键字 */
    private String name;
    /** 口径关键字 */
    private String definition;
    /** 来源类型 */
    private String sourceType;
    /** 来源编码 */
    private String sourceCode;
    /** 标签列表，支持传入逗号分隔文本 */
    private List<String> tags = new ArrayList<>();
    /** 数据类型 */
    private String dataType;
    /** 变量状态 */
    private String variableStatus;
    /** 返回数量上限 */
    private Integer limit = 50;
}
