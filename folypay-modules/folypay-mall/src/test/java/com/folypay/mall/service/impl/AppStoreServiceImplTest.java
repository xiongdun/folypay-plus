package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.MallStore;
import com.folypay.mall.domain.vo.MallStoreVo;
import com.folypay.mall.domain.vo.app.AppStoreVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.enums.LangEnum;
import com.folypay.mall.mapper.MallStoreMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 对客门店单元测试(最近门店/距离排序/停用过滤/手动筛选/详情)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class AppStoreServiceImplTest {

    private static final BigDecimal LAT = new BigDecimal("19.0000");
    private static final BigDecimal LNG = new BigDecimal("-99.0000");

    @BeforeAll
    static void initTableInfo() {
        // 查询条件按实体字段解析列名,需要先初始化表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MallStore.class);
    }

    @Mock
    private MallStoreMapper storeMapper;

    @InjectMocks
    private AppStoreServiceImpl appStoreService;

    private MallStoreVo store(long id, String nameEs, String municipality, String latOffset, String status) {
        MallStoreVo vo = new MallStoreVo();
        vo.setStoreId(id);
        vo.setNameEs(nameEs);
        vo.setMunicipality(municipality);
        vo.setPostalCode("06000");
        vo.setStreet("Av. Reforma");
        vo.setNumExterior("100");
        vo.setState("Ciudad de México");
        vo.setLatitude(LAT.add(new BigDecimal(latOffset)));
        vo.setLongitude(LNG);
        vo.setStatus(status);
        return vo;
    }

    @Test
    @SuppressWarnings("unchecked")
    void testQueryNearest_ReturnsClosestStoreWithDistance() {
        when(storeMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of(
            store(1L, "Lejana", "Gustavo A. Madero", "2.0", EnableStatusEnum.ENABLE.getCode()),
            store(2L, "Cercana", "Cuauhtémoc", "0.0", EnableStatusEnum.ENABLE.getCode()),
            store(3L, "Media", "Benito Juárez", "1.0", EnableStatusEnum.ENABLE.getCode())));

        AppStoreVo nearest = appStoreService.queryNearest(LAT, LNG, LangEnum.ES);

        assertEquals(2L, nearest.getStoreId());
        assertEquals("Cercana", nearest.getName());
        assertEquals(0, nearest.getDistanceKm().compareTo(BigDecimal.ZERO));
        // 查询条件限定为启用状态,停用门店不会进入距离计算
        ArgumentCaptor<Wrapper<MallStore>> captor = ArgumentCaptor.forClass(Wrapper.class);
        verify(storeMapper).selectVoList(captor.capture());
        LambdaQueryWrapper<MallStore> wrapper = (LambdaQueryWrapper<MallStore>) captor.getValue();
        assertTrue(wrapper.getSqlSegment().contains("status"));
        assertTrue(wrapper.getParamNameValuePairs().containsValue(EnableStatusEnum.ENABLE.getCode()));
    }

    @Test
    void testQueryList_SortedByDistanceAscending() {
        when(storeMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of(
            store(1L, "Lejana", "A", "2.0", EnableStatusEnum.ENABLE.getCode()),
            store(3L, "Media", "B", "1.0", EnableStatusEnum.ENABLE.getCode()),
            store(2L, "Cercana", "C", "0.0", EnableStatusEnum.ENABLE.getCode())));

        List<AppStoreVo> list = appStoreService.queryList(LAT, LNG, null, null, LangEnum.ZH);

        assertEquals(List.of(2L, 3L, 1L), list.stream().map(AppStoreVo::getStoreId).toList());
        assertEquals(3, list.get(2).getDistanceKm().compareTo(list.get(1).getDistanceKm()) > 0 ? 3 : 0);
        assertTrue(list.stream().allMatch(vo -> vo.getDistanceKm() != null));
    }

    @Test
    void testQueryNearest_WhenNoStore_ThenNull() {
        when(storeMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of());

        assertNull(appStoreService.queryNearest(LAT, LNG, LangEnum.ES));
        assertTrue(appStoreService.queryList(LAT, LNG, null, null, LangEnum.ES).isEmpty());
    }

    @Test
    void testQueryList_WithoutCoordinates_FiltersByMunicipalityAndHasNoDistance() {
        MallStoreVo other = store(2L, "Dos", "Benito Juárez", "1.0", EnableStatusEnum.ENABLE.getCode());
        other.setPostalCode("03100");
        when(storeMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of(
            store(1L, "Uno", "Cuauhtémoc", "0.0", EnableStatusEnum.ENABLE.getCode()), other));

        List<AppStoreVo> byMunicipality = appStoreService.queryList(null, null, "cuauhtémoc", null, LangEnum.ES);

        assertEquals(List.of(1L), byMunicipality.stream().map(AppStoreVo::getStoreId).toList());
        assertNull(byMunicipality.get(0).getDistanceKm());
        assertEquals(1, appStoreService.queryList(null, null, null, "06000", LangEnum.ES).size());
        assertTrue(appStoreService.queryList(null, null, null, "99999", LangEnum.ES).isEmpty());
    }

    @Test
    void testQueryById_DisabledOrMissing_ThenUnavailable() {
        when(storeMapper.selectVoById(1L)).thenReturn(store(1L, "Uno", "X", "0.0", EnableStatusEnum.DISABLE.getCode()));
        assertThrows(ServiceException.class, () -> appStoreService.queryById(1L, LangEnum.ES));

        when(storeMapper.selectVoById(2L)).thenReturn(null);
        assertThrows(ServiceException.class, () -> appStoreService.queryById(2L, LangEnum.ES));
    }

    @Test
    void testFullAddress_MexicanFormat() {
        MallStoreVo vo = store(1L, "Uno", "Cuauhtémoc", "0.0", EnableStatusEnum.ENABLE.getCode());
        vo.setColonia("Centro");
        vo.setNumInterior("3A");
        when(storeMapper.selectVoById(1L)).thenReturn(vo);

        AppStoreVo detail = appStoreService.queryById(1L, LangEnum.ES);

        assertEquals("Av. Reforma 100 Int. 3A, Col. Centro, Cuauhtémoc, Ciudad de México, C.P. 06000", detail.getFullAddress());
    }

}
