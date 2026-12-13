package com.folypay.credit.api.domain.apply;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 行为数据上传结果(只含摘要, 不含任何明文)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class RemoteBehaviorUploadResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 行为数据摘要ID
     */
    private Long behaviorId;

    /**
     * 授信申请ID
     */
    private Long applyId;

    /**
     * 数据类型
     */
    private String behaviorType;

    /**
     * 条数
     */
    private Integer recordCount;

    /**
     * 哈希索引条数
     */
    private Integer hashCount;

    /**
     * 加密文件地址
     */
    private String fileUrl;

    /**
     * 文件哈希(SHA-256)
     */
    private String fileHash;

}
