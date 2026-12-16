package com.folypay.mall.service;

import com.folypay.mall.domain.bo.MallStoreBo;
import com.folypay.mall.domain.vo.MallStoreVo;

import java.util.Collection;
import java.util.List;

/**
 * 门店Service接口
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface IMallStoreService {

    /**
     * 查询门店
     *
     * @param storeId 主键
     * @return 门店
     */
    MallStoreVo queryById(Long storeId);

    /**
     * 查询门店列表
     *
     * @param bo 查询条件
     * @return 门店列表
     */
    List<MallStoreVo> queryList(MallStoreBo bo);

    /**
     * 新增门店
     *
     * @param bo 门店
     * @return 是否新增成功
     */
    Boolean insertByBo(MallStoreBo bo);

    /**
     * 修改门店
     *
     * @param bo 门店
     * @return 是否修改成功
     */
    Boolean updateByBo(MallStoreBo bo);

    /**
     * 校验并批量删除门店
     *
     * @param ids     待删除的主键集合
     * @param isValid 是否进行有效性校验
     * @return 是否删除成功
     */
    Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid);
}
