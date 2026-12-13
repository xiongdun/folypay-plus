package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.domain.bo.MallStoreBo;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 门店单元测试(经纬度范围校验/增值税率默认值)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallStoreServiceImplTest {

    @Mock
    private com.folypay.mall.mapper.MallStoreMapper storeMapper;

    @InjectMocks
    private MallStoreServiceImpl storeService;

    private MallStoreBo validBo() {
        MallStoreBo bo = new MallStoreBo();
        bo.setNameEs("Sucursal Centro");
        bo.setState("Ciudad de México");
        bo.setMunicipality("Cuauhtémoc");
        bo.setStreet("Av. Reforma");
        bo.setLatitude(new BigDecimal("19.4326"));
        bo.setLongitude(new BigDecimal("-99.1332"));
        return bo;
    }

    @Test
    void testValidStore_WhenLatitudeOutOfRange_ThenReject() {
        MallStoreBo bo = validBo();
        bo.setLatitude(new BigDecimal("90.5"));
        ServiceException ex = assertThrows(ServiceException.class, () -> storeService.insertByBo(bo));
        assertEquals("纬度须在-90至90之间", ex.getMessage());
    }

    @Test
    void testValidStore_WhenLongitudeOutOfRange_ThenReject() {
        MallStoreBo bo = validBo();
        bo.setLongitude(new BigDecimal("-180.5"));
        ServiceException ex = assertThrows(ServiceException.class, () -> storeService.insertByBo(bo));
        assertEquals("经度须在-180至180之间", ex.getMessage());
    }

    @Test
    void testValidStore_WhenCoordinatesMissing_ThenReject() {
        MallStoreBo bo = validBo();
        bo.setLatitude(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> storeService.insertByBo(bo));
        assertEquals("门店经纬度不能为空", ex.getMessage());
    }

    @Test
    void testValidStore_WhenAddressMissing_ThenReject() {
        MallStoreBo bo = validBo();
        bo.setMunicipality("");
        ServiceException ex = assertThrows(ServiceException.class, () -> storeService.insertByBo(bo));
        assertEquals("门店的州、市、街道不能为空", ex.getMessage());
    }

    @Test
    void testIvaRate_DefaultIsSixteen() {
        assertEquals(0, new BigDecimal("16.00").compareTo(MallStoreServiceImpl.resolveIvaRate(null)));
        assertEquals(0, new BigDecimal("8.00").compareTo(MallStoreServiceImpl.resolveIvaRate(new BigDecimal("8.00"))));
    }

}
