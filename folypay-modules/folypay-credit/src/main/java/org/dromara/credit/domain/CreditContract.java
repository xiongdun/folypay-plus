package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 授信合同 credit_contract
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_contract")
public class CreditContract extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "contract_id")
    private Long contractId;

    /**
     * 授信合同编号
     */
    private String contractNo;

    /**
     * 关联授信申请ID
     */
    private Long applyId;

    /**
     * 客户ID
     */
    private Long customerId;

    /**
     * 产品ID
     */
    private Long productId;

    /**
     * 合同额度
     */
    private BigDecimal contractAmount;

    /**
     * 币种
     */
    private String currency;

    /**
     * 执行年利率
     */
    private BigDecimal interestRate;

    /**
     * CAT总年化成本
     */
    private BigDecimal catRate;

    /**
     * 签订日期
     */
    private LocalDateTime signDate;

    /**
     * 生效日期
     */
    private LocalDateTime effectiveDate;

    /**
     * 到期日期
     */
    private LocalDateTime expireDate;

    /**
     * 合同文件(OSS)
     */
    private String fileUrl;

    /**
     * 合作方请求流水号
     */
    private String partnerReqNo;

    /**
     * 签约流程状态
     */
    private String processStatus;

    /**
     * 合同状态
     */
    private String bizStatus;

    /**
     * 备注
     */
    private String remark;

    /**
     * 删除标志(0存在 1删除)
     */
    @TableLogic
    private String delFlag;

}
