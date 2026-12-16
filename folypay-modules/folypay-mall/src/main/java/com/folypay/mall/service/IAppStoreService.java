package com.folypay.mall.service;

import com.folypay.mall.domain.vo.app.AppStoreVo;
import com.folypay.mall.enums.LangEnum;

import java.math.BigDecimal;
import java.util.List;

/**
 * 对客门店Service接口(最近门店/按距离排序的门店列表/手动筛选)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IAppStoreService {

    /**
     * 查询距离客户位置最近的启用门店
     *
     * @param latitude 客户纬度
     * @param longitude 客户经度
     * @param lang      客户语言
     * @return 最近门店及距离,没有启用门店时返回 null
     */
    AppStoreVo queryNearest(BigDecimal latitude, BigDecimal longitude, LangEnum lang);

    /**
     * 查询启用的门店:提供坐标时按距离升序返回并附带距离,否则按城市或邮编筛选且不附带距离
     *
     * @param latitude     客户纬度,可为空
     * @param longitude    客户经度,可为空
     * @param municipality 城市筛选条件,可为空
     * @param postalCode   邮编筛选条件,可为空
     * @param lang         客户语言
     * @return 门店列表
     */
    List<AppStoreVo> queryList(BigDecimal latitude, BigDecimal longitude, String municipality, String postalCode, LangEnum lang);

    /**
     * 查询启用门店的详情
     *
     * @param storeId 门店ID
     * @param lang    客户语言
     * @return 门店详情
     */
    AppStoreVo queryById(Long storeId, LangEnum lang);
}
