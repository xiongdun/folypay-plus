package com.folypay.workflow.domain.vo;

import lombok.Data;
import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;

import java.io.Serial;
import java.io.Serializable;

/**
 * 抄送对象
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class FlowCopyVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 用户id
     */
    private Long userId;

    /**
     * 用户昵称
     */
    @Translation(type = TransConstant.USER_ID_TO_NICKNAME, mapper = "userId")
    private String nickName;

    /**
     * flow copy vo
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public FlowCopyVo(Long userId) {
        this.userId = userId;
    }

}
