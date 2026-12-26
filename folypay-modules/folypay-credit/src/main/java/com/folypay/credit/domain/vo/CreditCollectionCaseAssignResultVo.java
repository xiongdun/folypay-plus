package com.folypay.credit.domain.vo;

import com.folypay.credit.domain.CreditCollectionAssignment;
import com.folypay.credit.domain.CreditCollectionCase;
import lombok.Data;

import java.io.Serializable;

/** 逾期自动建案与分派结果。 */
@Data
public class CreditCollectionCaseAssignResultVo implements Serializable {
    private CreditCollectionCase collectionCase;
    private CreditCollectionAssignment assignment;
    private boolean duplicate;
    private boolean assigned;
    private String resultCode;
}
