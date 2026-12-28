package com.folypay.mall.store;

import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalSyncCheckpoint;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalSyncCheckpointMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.store.service.StoreAccessService;
import com.folypay.mall.store.service.StoreCatalogService;
import com.folypay.mall.store.service.StoreSession;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.store.service.StoreWorkbenchProperties;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class StoreCatalogServiceTest {
    @Mock private StoreAccessService accessService;
    @Mock private FoalIntegrationProperties foalProperties;
    @Mock private FoalExternalMappingMapper mappingMapper;
    @Mock private FoalSyncCheckpointMapper checkpointMapper;
    @Mock private MallGoodsMapper goodsMapper;

    private StoreWorkbenchProperties storeProperties;
    private StoreCatalogService service;

    @BeforeEach
    void setUp() {
        com.baomidou.mybatisplus.core.metadata.TableInfoHelper.initTableInfo(
            new org.apache.ibatis.builder.MapperBuilderAssistant(
                new com.baomidou.mybatisplus.core.MybatisConfiguration(), ""),
            com.folypay.mall.domain.MallGoods.class);
        storeProperties = new StoreWorkbenchProperties();
        service = new StoreCatalogService(accessService, storeProperties, foalProperties, mappingMapper,
            checkpointMapper, goodsMapper, JsonMapper.builder().build());
        when(accessService.require("store:order:list")).thenReturn(new StoreSession(10L, 2L, Set.of("store:*")));
    }

    @Test
    void localCatalogProjectsOnShelfGoodsWithoutStock() {
        when(foalProperties.isEnabled()).thenReturn(false);
        MallGoods goods = goods(201L, GoodsStatusEnum.ON_SHELF.getCode());
        when(goodsMapper.selectList(any())).thenReturn(List.of(goods));

        StoreWorkbenchModels.CatalogResponse response = service.catalog();

        assertEquals("LOCAL", response.getSource());
        assertTrue(response.isRealtime());
        assertEquals(1, response.getItems().size());
        StoreWorkbenchModels.CatalogItem item = response.getItems().getFirst();
        assertEquals(201L, item.getGoodsId());
        assertEquals("Modelo S", item.getModelNameEs());
        assertEquals(new BigDecimal("12999.00"), item.getPrice());
        assertEquals(new BigDecimal("2000.00"), item.getMinDownPayment());
        assertEquals("LOCAL", item.getSource());
        String json = JsonMapper.builder().build().writeValueAsString(response);
        assertFalse(json.contains("stock"));
        assertFalse(json.contains("inventory"));
    }

    @Test
    void foalCatalogProjectsSyncedProductSnapshotAndSkipsOffShelfOrInvalidMappings() {
        when(foalProperties.isEnabled()).thenReturn(true);
        FoalSyncCheckpoint checkpoint = new FoalSyncCheckpoint();
        checkpoint.setSyncType("PRODUCT");
        checkpoint.setLastSuccessTime(LocalDateTime.of(2026, 12, 20, 8, 0));
        when(checkpointMapper.selectOne(any())).thenReturn(checkpoint);
        FoalExternalMapping mapping = new FoalExternalMapping();
        mapping.setMappingId(1L);
        mapping.setMappingType("PRODUCT");
        mapping.setOwnerSystem("NEW");
        mapping.setInternalId("201");
        mapping.setPayloadData("{\"name\":\"Moto FOAL\",\"model\":\"F-125\",\"configuration\":\"ABS\","
            + "\"colors\":[\"Roja\",{\"name\":\"Negra\"}],\"price\":\"28999.00\",\"minDownPayment\":\"3000.00\","
            + "\"currency\":\"MXN\"}");
        FoalExternalMapping offShelf = new FoalExternalMapping();
        offShelf.setMappingId(2L);
        offShelf.setInternalId("202");
        offShelf.setPayloadData("{\"name\":\"Hidden\"}");
        when(mappingMapper.selectList(any())).thenReturn(List.of(mapping, offShelf));
        MallGoods onShelf = goods(201L, GoodsStatusEnum.ON_SHELF.getCode());
        MallGoods hidden = goods(202L, GoodsStatusEnum.OFF_SHELF.getCode());
        when(goodsMapper.selectById(201L)).thenReturn(onShelf);
        when(goodsMapper.selectById(202L)).thenReturn(hidden);

        StoreWorkbenchModels.CatalogResponse response = service.catalog();

        assertEquals("FOAL", response.getSource());
        assertFalse(response.isRealtime());
        assertEquals(checkpoint.getLastSuccessTime(), response.getSnapshotAt());
        assertEquals(1, response.getItems().size());
        StoreWorkbenchModels.CatalogItem item = response.getItems().getFirst();
        assertEquals(201L, item.getGoodsId());
        assertEquals("Moto FOAL", item.getModelNameEs());
        assertEquals("F-125", item.getModel());
        assertEquals("ABS", item.getConfiguration());
        assertEquals(List.of("Roja", "Negra"), item.getColors());
        assertEquals(new BigDecimal("28999.00"), item.getPrice());
        assertEquals(new BigDecimal("3000.00"), item.getMinDownPayment());
        assertEquals("FOAL", item.getSource());
        assertFalse(item.isRealtime());
    }

    @Test
    void foalCatalogWithoutSuccessfulSyncReturnsEmptyMessageAndLocalFallbackWhenDisabled() {
        when(foalProperties.isEnabled()).thenReturn(true);
        when(checkpointMapper.selectOne(any())).thenReturn(null);
        StoreWorkbenchModels.CatalogResponse unsynced = service.catalog();
        assertTrue(unsynced.getItems().isEmpty());
        assertEquals("FOAL 车型目录尚未成功同步", unsynced.getMessage());
        verifyNoInteractions(mappingMapper);

        when(foalProperties.isEnabled()).thenReturn(false);
        when(goodsMapper.selectList(any())).thenReturn(List.of());
        StoreWorkbenchModels.CatalogResponse fallback = service.catalog();
        assertEquals("LOCAL", fallback.getSource());
        assertTrue(fallback.getItems().isEmpty());
    }

    private MallGoods goods(Long id, String status) {
        MallGoods goods = new MallGoods();
        goods.setGoodsId(id);
        goods.setStatus(status);
        goods.setModel("Modelo S");
        goods.setNameEs("Modelo S");
        goods.setNameZh("型号S");
        goods.setNameEn("Model S");
        goods.setDescriptionZh("配置描述");
        goods.setPrice(new BigDecimal("12999.00"));
        goods.setCurrency("MXN");
        goods.setMinDownPayment(new BigDecimal("2000.00"));
        goods.setStockQuantity(10);
        goods.setSortOrder(1);
        return goods;
    }
}
