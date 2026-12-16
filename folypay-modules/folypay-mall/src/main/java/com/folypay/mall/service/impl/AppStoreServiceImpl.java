package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.core.ContentLang;
import com.folypay.mall.core.GeoCalculator;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.domain.vo.app.AppStoreVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.service.IAppStoreService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.StringJoiner;

/**
 * 对客门店Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class AppStoreServiceImpl implements IAppStoreService {

    private final MallStoreMapper storeMapper;

    /**
     * 查询距离客户位置最近的启用门店
     *
     * @param latitude 客户纬度
     * @param longitude 客户经度
     * @param lang      客户语言
     * @return 最近门店及距离,没有启用门店时返回 null
     */
    @Override
    public AppStoreVo queryNearest(BigDecimal latitude, BigDecimal longitude, LangEnum lang) {
        return queryList(latitude, longitude, null, null, lang).stream()
            .min(Comparator.comparing(AppStoreVo::getDistanceKm))
            .orElse(null);
    }

    /**
     * 查询启用的门店
     *
     * @param latitude     客户纬度
     * @param longitude    客户经度
     * @param municipality 城市筛选条件
     * @param postalCode   邮编筛选条件
     * @param lang         客户语言
     * @return 门店列表
     */
    @Override
    public List<AppStoreVo> queryList(BigDecimal latitude, BigDecimal longitude, String municipality, String postalCode, LangEnum lang) {
        boolean withCoordinates = latitude != null && longitude != null;
        if (withCoordinates) {
            // 门店数量有限,全部计算直线距离后排序
            return queryEnabledStores().stream()
                .map(vo -> {
                    AppStoreVo store = toAppStore(vo, lang);
                    store.setDistanceKm(GeoCalculator.distanceKm(latitude, longitude, vo.getLatitude(), vo.getLongitude()));
                    return store;
                })
                .sorted(Comparator.comparing(AppStoreVo::getDistanceKm))
                .toList();
        }
        return queryEnabledStores().stream()
            .filter(vo -> StringUtils.isBlank(municipality)
                || municipality.trim().equalsIgnoreCase(StringUtils.trim(vo.getMunicipality())))
            .filter(vo -> StringUtils.isBlank(postalCode)
                || postalCode.trim().equals(StringUtils.trim(vo.getPostalCode())))
            .map(vo -> toAppStore(vo, lang))
            .toList();
    }

    /**
     * 查询启用门店的详情
     *
     * @param storeId 门店ID
     * @param lang    客户语言
     * @return 门店详情
     */
    @Override
    public AppStoreVo queryById(Long storeId, LangEnum lang) {
        MallStoreVo store = storeMapper.selectVoById(storeId);
        if (store == null || !EnableStatusEnum.ENABLE.getCode().equals(store.getStatus())) {
            throw new ServiceException("门店不存在或已停用");
        }
        return toAppStore(store, lang);
    }

    private List<MallStoreVo> queryEnabledStores() {
        LambdaQueryWrapper<MallStore> wrapper = QueryBuilder.lambda(MallStore.class)
            .eq(true, MallStore::getStatus, EnableStatusEnum.ENABLE.getCode())
            .orderByAsc(MallStore::getSortOrder)
            .orderByAsc(MallStore::getStoreId)
            .build();
        return storeMapper.selectVoList(wrapper);
    }

    private AppStoreVo toAppStore(MallStoreVo vo, LangEnum lang) {
        AppStoreVo store = new AppStoreVo();
        store.setStoreId(vo.getStoreId());
        store.setName(ContentLang.resolve(lang, vo.getNameEs(), vo.getNameZh(), vo.getNameEn()));
        store.setPhone(vo.getPhone());
        store.setWhatsapp(vo.getWhatsapp());
        store.setBusinessHours(vo.getBusinessHours());
        store.setState(vo.getState());
        store.setMunicipality(vo.getMunicipality());
        store.setColonia(vo.getColonia());
        store.setStreet(vo.getStreet());
        store.setNumExterior(vo.getNumExterior());
        store.setNumInterior(vo.getNumInterior());
        store.setPostalCode(vo.getPostalCode());
        store.setAddressReference(vo.getAddressReference());
        store.setFullAddress(buildFullAddress(vo));
        store.setLatitude(vo.getLatitude());
        store.setLongitude(vo.getLongitude());
        store.setIvaRate(vo.getIvaRate());
        store.setSupportPickup(vo.getSupportPickup());
        return store;
    }

    /**
     * 按墨西哥地址习惯拼接完整地址:街道 室外门牌号(室内门牌号), 社区, 市, 州, 邮编
     */
    private String buildFullAddress(MallStoreVo vo) {
        String streetPart = StringUtils.isBlank(vo.getNumInterior())
            ? StringUtils.trimToEmpty(vo.getStreet()) + " " + StringUtils.trimToEmpty(vo.getNumExterior())
            : StringUtils.trimToEmpty(vo.getStreet()) + " " + StringUtils.trimToEmpty(vo.getNumExterior())
                + " Int. " + StringUtils.trimToEmpty(vo.getNumInterior());
        StringJoiner joiner = new StringJoiner(", ");
        joiner.add(StringUtils.trimToNull(streetPart));
        if (StringUtils.isNotBlank(vo.getColonia())) {
            joiner.add("Col. " + vo.getColonia().trim());
        }
        joiner.add(StringUtils.trimToNull(vo.getMunicipality()));
        joiner.add(StringUtils.trimToNull(vo.getState()));
        if (StringUtils.isNotBlank(vo.getPostalCode())) {
            joiner.add("C.P. " + vo.getPostalCode().trim());
        }
        return joiner.toString();
    }

}
