package com.folypay.credit.admin.domain.vo;

import com.folypay.credit.domain.vo.CreditContractVo;
import com.folypay.credit.domain.vo.CreditLineLogVo;
import com.folypay.credit.domain.vo.CreditLineVo;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 额度账户管理详情：账户快照、所在授信合同、变动流水与待复核记录。
 */
@Data
public class CreditLineAdminDetailVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private CreditLineVo line;

    private CreditContractVo contract;

    private List<CreditLineLogVo> logs = new ArrayList<>();

    private List<CreditAdminReviewVo> reviews = new ArrayList<>();
}
