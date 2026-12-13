package org.dromara.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import org.dromara.credit.domain.CreditCustomerBuro;

import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件征信信息业务对象 credit_customer_buro
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBuro.class, reverseConvertGenerate = false)
public class CreditCustomerBuroBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private Long applyId;
    private Long customerId;
    private String documentType;
    private String documentNumber;
    private String customerName;
    private Integer buroScore;
    private String mop;
    private Integer queryCount;
    private String reportNo;
    private String reportUrl;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
