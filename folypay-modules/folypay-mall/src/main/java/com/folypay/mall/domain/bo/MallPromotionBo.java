package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallPromotion;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 促销活动业务对象 mall_promotion
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
@AutoMapper(target = MallPromotion.class, reverseConvertGenerate = false)
public class MallPromotionBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 促销活动ID
     */
    @NotNull(message = "促销活动ID不能为空", groups = EditGroup.class)
    private Long promotionId;

    /**
     * 西班牙语活动标题
     */
    @NotBlank(message = "西班牙语活动标题不能为空", groups = {AddGroup.class, EditGroup.class})
    private String titleEs;

    /**
     * 中文活动标题
     */
    private String titleZh;

    /**
     * 英文活动标题
     */
    private String titleEn;

    /**
     * 西班牙语活动描述
     */
    private String descriptionEs;

    /**
     * 中文活动描述
     */
    private String descriptionZh;

    /**
     * 英文活动描述
     */
    private String descriptionEn;

    /**
     * 封面图OSS文件编号
     */
    @NotNull(message = "活动封面图不能为空", groups = {AddGroup.class, EditGroup.class})
    private Long coverOssId;

    /**
     * 活动开始时间(墨西哥城时间)
     */
    @NotNull(message = "活动开始时间不能为空", groups = {AddGroup.class, EditGroup.class})
    private LocalDateTime startTime;

    /**
     * 活动结束时间(墨西哥城时间)
     */
    @NotNull(message = "活动结束时间不能为空", groups = {AddGroup.class, EditGroup.class})
    private LocalDateTime endTime;

    /**
     * 显示顺序
     */
    private Integer sortOrder;

    /**
     * 状态(ENABLE启用 DISABLE停用)
     */
    private String status;

    /**
     * 关联的商品ID列表(不落活动表,保存时维护活动商品关联)
     */
    private List<Long> goodsIds;

    /**
     * 备注
     */
    private String remark;

    /**
     * 请求参数
     */
    private Map<String, Object> params = new HashMap<>();
}
