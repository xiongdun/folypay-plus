package com.folypay.credit.domain.bo;

import io.github.linpeilie.annotations.AutoMapper;
import lombok.Data;
import com.folypay.credit.domain.CreditCustomerBehaviorItem;
import java.io.Serial;
import java.io.Serializable;
import java.util.HashMap;
import java.util.Map;

/**
 * 进件行为数据哈希索引视图对象 credit_customer_behavior_item
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = CreditCustomerBehaviorItem.class, reverseConvertGenerate = false)
public class CreditCustomerBehaviorItemBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long behaviorId;

    private Long applyId;

    private Long customerId;

    private String hashType;

    private String hashValue;

    private String keyVersion;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();

}
