package org.dromara.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 进件征信信息(Buro de Credito, 首期mock)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class BuroInfo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 征信评分
     */
    private Integer buroScore;

    /**
     * MOP逾期状态(Manner of Payment)
     */
    private String mop;

    /**
     * 查询次数
     */
    private Integer queryCount;

    /**
     * 报告编号
     */
    private String reportNo;

    /**
     * 报告原文URL
     */
    private String reportUrl;

}
