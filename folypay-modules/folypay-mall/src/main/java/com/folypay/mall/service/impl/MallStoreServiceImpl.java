package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.bo.MallStoreBo;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import com.folypay.mall.service.IMallStoreService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

/**
 * 门店Service业务层处理
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class MallStoreServiceImpl implements IMallStoreService {

    /**
     * 墨西哥增值税标准税率(百分比),门店未填写增值税率时的默认值
     */
    static final BigDecimal DEFAULT_IVA_RATE = new BigDecimal("16.00");

    private static final String FLAG_YES = "1";

    private final MallStoreMapper storeMapper;

    /**
     * 查询门店
     *
     * @param storeId 主键
     * @return 门店
     */
    @Override
    public MallStoreVo queryById(Long storeId) {
        return storeMapper.selectVoById(storeId);
    }

    /**
     * 查询门店列表
     *
     * @param bo 查询条件
     * @return 门店列表
     */
    @Override
    public List<MallStoreVo> queryList(MallStoreBo bo) {
        return storeMapper.selectVoList(buildQueryWrapper(bo));
    }

    private LambdaQueryWrapper<MallStore> buildQueryWrapper(MallStoreBo bo) {
        return QueryBuilder.lambda(MallStore.class)
            .likeIfText(MallStore::getNameEs, bo.getNameEs())
            .eqIfText(MallStore::getStatus, bo.getStatus())
            .eqIfText(MallStore::getState, bo.getState())
            .eqIfText(MallStore::getMunicipality, bo.getMunicipality())
            .eqIfText(MallStore::getPostalCode, bo.getPostalCode())
            .orderByAsc(MallStore::getSortOrder)
            .orderByAsc(MallStore::getStoreId)
            .build();
    }

    /**
     * 新增门店
     *
     * @param bo 门店
     * @return 是否新增成功
     */
    @Override
    public Boolean insertByBo(MallStoreBo bo) {
        // 校验在前,保证数据不合法时不写入任何数据
        validStore(bo);
        MallStore add = MapstructUtils.convert(bo, MallStore.class);
        fillDefault(add);
        boolean flag = storeMapper.insert(add) > 0;
        if (flag) {
            bo.setStoreId(add.getStoreId());
        }
        return flag;
    }

    /**
     * 修改门店
     *
     * @param bo 门店
     * @return 是否修改成功
     */
    @Override
    public Boolean updateByBo(MallStoreBo bo) {
        validStore(bo);
        MallStore update = MapstructUtils.convert(bo, MallStore.class);
        fillDefault(update);
        return storeMapper.updateById(update) > 0;
    }

    /**
     * 校验并批量删除门店
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        if (isValid) {
            // 门店为逻辑删除,历史订单保存了下单时的门店名称,不受影响
        }
        return storeMapper.deleteByIds(ids) > 0;
    }

    /**
     * 保存前的业务校验:西班牙语名称与地址必填、经纬度在有效范围内
     */
    void validStore(MallStoreBo bo) {
        if (StringUtils.isBlank(bo.getNameEs())) {
            throw new ServiceException("西班牙语门店名不能为空");
        }
        if (StringUtils.isBlank(bo.getState()) || StringUtils.isBlank(bo.getMunicipality())
            || StringUtils.isBlank(bo.getStreet())) {
            throw new ServiceException("门店的州、市、街道不能为空");
        }
        if (bo.getLatitude() == null || bo.getLongitude() == null) {
            throw new ServiceException("门店经纬度不能为空");
        }
        if (bo.getLatitude().compareTo(BigDecimal.valueOf(-90)) < 0 || bo.getLatitude().compareTo(BigDecimal.valueOf(90)) > 0) {
            throw new ServiceException("纬度须在-90至90之间");
        }
        if (bo.getLongitude().compareTo(BigDecimal.valueOf(-180)) < 0 || bo.getLongitude().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new ServiceException("经度须在-180至180之间");
        }
    }

    /**
     * 解析门店适用的增值税率:未填写时取墨西哥标准税率 16%
     *
     * @param ivaRate 后台填写的增值税率
     * @return 生效的增值税率
     */
    public static BigDecimal resolveIvaRate(BigDecimal ivaRate) {
        return ivaRate == null ? DEFAULT_IVA_RATE : ivaRate;
    }

    private void fillDefault(MallStore store) {
        store.setIvaRate(resolveIvaRate(store.getIvaRate()));
        if (StringUtils.isBlank(store.getStatus())) {
            store.setStatus(EnableStatusEnum.ENABLE.getCode());
        }
        if (StringUtils.isBlank(store.getSupportPickup())) {
            store.setSupportPickup(FLAG_YES);
        }
        if (store.getSortOrder() == null) {
            store.setSortOrder(0);
        }
    }

}
