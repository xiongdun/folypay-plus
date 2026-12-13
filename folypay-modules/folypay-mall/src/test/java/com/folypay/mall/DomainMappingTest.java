package com.folypay.mall;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.common.translation.annotation.Translation;
import com.folypay.mall.domain.MallBanner;
import com.folypay.mall.domain.MallCategory;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.domain.MallMember;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.MallOrderItem;
import com.folypay.mall.domain.MallPromotion;
import com.folypay.mall.domain.MallPromotionGoods;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.MallBannerBo;
import com.folypay.mall.domain.bo.MallCategoryBo;
import com.folypay.mall.domain.bo.MallGoodsBo;
import com.folypay.mall.domain.bo.MallOrderBo;
import com.folypay.mall.domain.bo.MallPromotionBo;
import com.folypay.mall.domain.bo.MallStoreBo;
import com.folypay.mall.domain.vo.MallBannerVo;
import com.folypay.mall.domain.vo.MallCategoryVo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import com.folypay.mall.domain.vo.MallOrderItemVo;
import com.folypay.mall.domain.vo.MallOrderVo;
import com.folypay.mall.domain.vo.MallPromotionVo;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.mapper.MallBannerMapper;
import com.folypay.mall.mapper.MallCategoryMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.mapper.MallMemberMapper;
import com.folypay.mall.mapper.MallOrderItemMapper;
import com.folypay.mall.mapper.MallOrderMapper;
import com.folypay.mall.mapper.MallPromotionGoodsMapper;
import com.folypay.mall.mapper.MallPromotionMapper;
import com.folypay.mall.mapper.MallStoreMapper;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 商城领域映射结构校验(表名/主键/逻辑删除/对象映射注解/图片地址翻译/Mapper继承)
 * 注: 真实数据库CRUD与图片地址翻译执行需在具备数据库与资源服务的环境验证
 *
 * @author xiongdun
 * @since 2026/12/13
 */
class DomainMappingTest {

    private void assertTable(Class<?> clazz, String table) {
        TableName annotation = clazz.getAnnotation(TableName.class);
        assertNotNull(annotation, clazz.getSimpleName() + " 应有 @TableName");
        assertEquals(table, annotation.value());
    }

    private void assertTableId(Class<?> clazz, String field) throws NoSuchFieldException {
        assertNotNull(clazz.getDeclaredField(field).getAnnotation(TableId.class),
            clazz.getSimpleName() + "." + field + " 应有 @TableId");
    }

    private void assertLogicDelete(Class<?> clazz) throws NoSuchFieldException {
        assertNotNull(clazz.getDeclaredField("delFlag").getAnnotation(TableLogic.class),
            clazz.getSimpleName() + " 应有 @TableLogic delFlag");
    }

    /**
     * 对象映射注解不保留到运行期, 以编译期生成的转换器类是否存在来判断映射是否生效
     */
    private void assertGeneratedConverter(Class<?> source, Class<?> target) {
        String name = source.getPackageName() + "." + source.getSimpleName() + "To" + target.getSimpleName() + "Mapper";
        assertDoesNotThrow(() -> Class.forName(name, false, Thread.currentThread().getContextClassLoader()),
            "缺少对象映射转换器 " + name);
    }

    private void assertOssTranslation(Class<?> clazz, String urlField, String mapperField) throws NoSuchFieldException {
        Translation annotation = clazz.getDeclaredField(urlField).getAnnotation(Translation.class);
        assertNotNull(annotation, clazz.getSimpleName() + "." + urlField + " 应有 @Translation");
        assertEquals(mapperField, annotation.mapper(), clazz.getSimpleName() + "." + urlField + " 的翻译来源字段不正确");
    }

    @Test
    void tableNames() {
        assertTable(MallCategory.class, "mall_category");
        assertTable(MallGoods.class, "mall_goods");
        assertTable(MallBanner.class, "mall_banner");
        assertTable(MallPromotion.class, "mall_promotion");
        assertTable(MallPromotionGoods.class, "mall_promotion_goods");
        assertTable(MallStore.class, "mall_store");
        assertTable(MallMember.class, "mall_member");
        assertTable(MallOrder.class, "mall_order");
        assertTable(MallOrderItem.class, "mall_order_item");
    }

    @Test
    void primaryKeys() throws NoSuchFieldException {
        assertTableId(MallCategory.class, "categoryId");
        assertTableId(MallGoods.class, "goodsId");
        assertTableId(MallBanner.class, "bannerId");
        assertTableId(MallPromotion.class, "promotionId");
        assertTableId(MallPromotionGoods.class, "promotionGoodsId");
        assertTableId(MallStore.class, "storeId");
        assertTableId(MallMember.class, "memberId");
        assertTableId(MallOrder.class, "orderId");
        assertTableId(MallOrderItem.class, "orderItemId");
    }

    @Test
    void logicDeleteExceptRelationTable() throws NoSuchFieldException {
        assertLogicDelete(MallCategory.class);
        assertLogicDelete(MallGoods.class);
        assertLogicDelete(MallBanner.class);
        assertLogicDelete(MallPromotion.class);
        assertLogicDelete(MallStore.class);
        assertLogicDelete(MallMember.class);
        assertLogicDelete(MallOrder.class);
        assertLogicDelete(MallOrderItem.class);
        assertThrows(NoSuchFieldException.class, () -> MallPromotionGoods.class.getDeclaredField("delFlag"),
            "活动商品关联表为纯关系表,不应有 delFlag");
    }

    @Test
    void boAndVoGeneratedConverters() {
        assertGeneratedConverter(MallCategoryBo.class, MallCategory.class);
        assertGeneratedConverter(MallGoodsBo.class, MallGoods.class);
        assertGeneratedConverter(MallBannerBo.class, MallBanner.class);
        assertGeneratedConverter(MallPromotionBo.class, MallPromotion.class);
        assertGeneratedConverter(MallStoreBo.class, MallStore.class);
        assertGeneratedConverter(MallOrderBo.class, MallOrder.class);
        assertGeneratedConverter(MallCategory.class, MallCategoryVo.class);
        assertGeneratedConverter(MallGoods.class, MallGoodsVo.class);
        assertGeneratedConverter(MallBanner.class, MallBannerVo.class);
        assertGeneratedConverter(MallPromotion.class, MallPromotionVo.class);
        assertGeneratedConverter(MallStore.class, MallStoreVo.class);
        assertGeneratedConverter(MallOrder.class, MallOrderVo.class);
        assertGeneratedConverter(MallOrderItem.class, MallOrderItemVo.class);
    }

    @Test
    void ossUrlTranslations() throws NoSuchFieldException {
        assertOssTranslation(MallCategoryVo.class, "iconUrl", "iconOssId");
        assertOssTranslation(MallGoodsVo.class, "coverUrl", "coverOssId");
        assertOssTranslation(MallGoodsVo.class, "imageUrls", "imageOssIds");
        assertOssTranslation(MallBannerVo.class, "imageUrl", "imageOssId");
        assertOssTranslation(MallPromotionVo.class, "coverUrl", "coverOssId");
        assertOssTranslation(MallOrderItemVo.class, "imageUrl", "imageOssId");
    }

    @Test
    void mappersExtendBaseMapperPlus() {
        Class<?>[] mappers = {MallCategoryMapper.class, MallGoodsMapper.class, MallBannerMapper.class,
            MallPromotionMapper.class, MallPromotionGoodsMapper.class, MallStoreMapper.class, MallMemberMapper.class,
            MallOrderMapper.class, MallOrderItemMapper.class};
        for (Class<?> m : mappers) {
            assertTrue(BaseMapperPlus.class.isAssignableFrom(m), m.getSimpleName() + " 应继承 BaseMapperPlus");
        }
    }

}
