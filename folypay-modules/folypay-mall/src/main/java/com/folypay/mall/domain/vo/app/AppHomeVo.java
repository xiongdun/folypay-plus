package com.folypay.mall.domain.vo.app;

import com.folypay.common.translation.annotation.Translation;
import com.folypay.common.translation.constant.TransConstant;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 对客首页内容视图对象(轮播图/一级分类/热门商品/进行中的促销活动)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Data
public class AppHomeVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /**
     * 启用的轮播图,按显示顺序排列
     */
    private List<AppBannerVo> banners;

    /**
     * 启用的一级分类,按显示顺序排列
     */
    private List<AppCategoryVo> categories;

    /**
     * 热门商品(已上架),按显示顺序排列
     */
    private List<AppGoodsVo> hotGoods;

    /**
     * 进行中的促销活动
     */
    private List<AppPromotionVo> promotions;

    /**
     * 轮播图
     */
    @Data
    public static class AppBannerVo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * 轮播图ID
         */
        private Long bannerId;

        /**
         * 标题(客户语言,缺失时为西班牙语)
         */
        private String title;

        /**
         * 图片OSS文件编号
         */
        private Long imageOssId;

        /**
         * 图片地址
         */
        @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "imageOssId")
        private String imageUrl;

        /**
         * 点击动作(NONE无 GOODS商品详情 PROMOTION促销活动 URL外部地址)
         */
        private String targetType;

        /**
         * 点击目标值
         */
        private String targetValue;
    }

    /**
     * 促销活动
     */
    @Data
    public static class AppPromotionVo implements Serializable {

        @Serial
        private static final long serialVersionUID = 1L;

        /**
         * 促销活动ID
         */
        private Long promotionId;

        /**
         * 活动标题(客户语言,缺失时为西班牙语)
         */
        private String title;

        /**
         * 活动描述(客户语言,缺失时为西班牙语)
         */
        private String description;

        /**
         * 封面图OSS文件编号
         */
        private Long coverOssId;

        /**
         * 封面图地址
         */
        @Translation(type = TransConstant.OSS_ID_TO_URL, mapper = "coverOssId")
        private String coverUrl;

        /**
         * 活动开始时间
         */
        private LocalDateTime startTime;

        /**
         * 活动结束时间
         */
        private LocalDateTime endTime;

        /**
         * 活动关联的商品(仅已上架)
         */
        private List<AppGoodsVo> goods;
    }
}
