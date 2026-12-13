package org.dromara.credit.domain;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.dromara.common.encrypt.annotation.EncryptField;
import org.dromara.common.mybatis.core.domain.BaseEntity;

import java.math.BigDecimal;

/**
 * 进件影像/证件资料 credit_customer_document(业务级, 1:N)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@EqualsAndHashCode(callSuper = true)
@TableName("credit_customer_document")
public class CreditCustomerDocument extends BaseEntity {

    /**
     * 主键
     */
    @TableId(value = "id")
    private Long id;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 自然人客户ID(冗余)
     */
    private Long customerId;

    /**
     * 证件类型(冗余)
     */
    private String documentType;

    /**
     * 证件号码(冗余)
     */
    @EncryptField
    private String documentNumber;

    /**
     * 客户姓名(冗余)
     */
    private String customerName;

    /**
     * 影像类型(INE_FRONT/INE_BACK/CURP/ADDRESS_PROOF/INCOME_PROOF/SELFIE/BANK_CARD)
     */
    private String docType;

    /**
     * 文件URL(OSS)
     */
    private String fileUrl;

    /**
     * OCR识别结果(json)
     */
    private String ocrResult;

    /**
     * 影像质量分
     */
    private BigDecimal qualityScore;

    /**
     * 防伪校验结果
     */
    private String antiFakeResult;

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
