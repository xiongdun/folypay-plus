package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CollectionRecordVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.RepayScheduleVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 催收详情：借据、计划、案件归属、人工/风险来源记录与时间线。
 */
@Data
public class CreditCollectionAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private LoanContractVo loanContract;

    private CreditCollectionCaseVo collectionCase;

    private List<RepayScheduleVo> schedules = new ArrayList<>();

    private List<CollectionRecordVo> records = new ArrayList<>();
}
