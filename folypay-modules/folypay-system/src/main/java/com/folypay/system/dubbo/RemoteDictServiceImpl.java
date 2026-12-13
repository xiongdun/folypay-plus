package com.folypay.system.dubbo;

import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.system.api.RemoteDictService;
import com.folypay.system.api.domain.vo.RemoteDictDataVo;
import com.folypay.system.api.domain.vo.RemoteDictTypeVo;
import com.folypay.system.domain.vo.SysDictDataVo;
import com.folypay.system.domain.vo.SysDictTypeVo;
import com.folypay.system.service.ISysDictTypeService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 字典服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
@DubboService
public class RemoteDictServiceImpl implements RemoteDictService {

    private final ISysDictTypeService sysDictTypeService;

    /**
     * remote根据字典类型查询字典
     *
     * @param dictType 字典类型
     * @return RemoteDictTypeVo
     * @see com.folypay.system.domain.convert.SysDictTypeVoConvert
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RemoteDictTypeVo selectDictTypeByType(String dictType) {
        SysDictTypeVo vo = sysDictTypeService.selectDictTypeByType(dictType);
        return MapstructUtils.convert(vo, RemoteDictTypeVo.class);
    }

    /**
     * remote根据字典类型查询字典数据
     *
     * @param dictType 字典类型
     * @return 字典数据集合信息
     * @see com.folypay.system.domain.convert.SysDictDataVoConvert
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteDictDataVo> selectDictDataByType(String dictType) {
        List<SysDictDataVo> list = sysDictTypeService.selectDictDataByType(dictType);
        return MapstructUtils.convert(list, RemoteDictDataVo.class);
    }

}
