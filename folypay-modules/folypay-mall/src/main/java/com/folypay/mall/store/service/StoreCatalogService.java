package com.folypay.mall.store.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.enums.GoodsStatusEnum;
import com.folypay.mall.integration.foal.config.FoalIntegrationProperties;
import com.folypay.mall.integration.foal.domain.FoalExternalMapping;
import com.folypay.mall.integration.foal.domain.FoalSyncCheckpoint;
import com.folypay.mall.integration.foal.mapper.FoalExternalMappingMapper;
import com.folypay.mall.integration.foal.mapper.FoalSyncCheckpointMapper;
import com.folypay.mall.mapper.MallGoodsMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 门店代客下单在售车型目录：FOAL 商品投影或本地在售商品，永不返回库存。 */
@Service
@RequiredArgsConstructor
public class StoreCatalogService {
    private final StoreAccessService accessService;
    private final StoreWorkbenchProperties storeProperties;
    private final FoalIntegrationProperties foalProperties;
    private final FoalExternalMappingMapper mappingMapper;
    private final FoalSyncCheckpointMapper checkpointMapper;
    private final MallGoodsMapper goodsMapper;
    private final JsonMapper jsonMapper;

    public StoreWorkbenchModels.CatalogResponse catalog() {
        accessService.require("store:order:list");
        if (foalProperties != null && foalProperties.isEnabled()) {
            return foalCatalog();
        }
        return localCatalog();
    }

    private StoreWorkbenchModels.CatalogResponse localCatalog() {
        List<MallGoods> goods = goodsMapper.selectList(Wrappers.<MallGoods>lambdaQuery()
            .eq(MallGoods::getStatus, GoodsStatusEnum.ON_SHELF.getCode())
            .orderByAsc(MallGoods::getSortOrder, MallGoods::getGoodsId));
        List<StoreWorkbenchModels.CatalogItem> items = new ArrayList<>();
        for (MallGoods good : goods) {
            StoreWorkbenchModels.CatalogItem item = new StoreWorkbenchModels.CatalogItem();
            item.setGoodsId(good.getGoodsId());
            item.setModelNameZh(good.getNameZh());
            item.setModelNameEs(good.getNameEs());
            item.setModelNameEn(good.getNameEn());
            item.setModel(good.getModel());
            item.setConfiguration(StringUtils.blankToDefault(good.getDescriptionZh(),
                StringUtils.blankToDefault(good.getDescriptionEs(), "")));
            item.setColors(List.of());
            item.setPrice(good.getPrice());
            item.setCurrency(good.getCurrency());
            item.setMinDownPayment(good.getMinDownPayment());
            item.setSource("LOCAL");
            item.setRealtime(true);
            item.setSnapshotAt(LocalDateTime.now());
            items.add(item);
        }
        StoreWorkbenchModels.CatalogResponse response = new StoreWorkbenchModels.CatalogResponse();
        response.setItems(items);
        response.setSource("LOCAL");
        response.setRealtime(true);
        response.setSnapshotAt(LocalDateTime.now());
        return response;
    }

    private StoreWorkbenchModels.CatalogResponse foalCatalog() {
        FoalSyncCheckpoint checkpoint = checkpointMapper.selectOne(Wrappers.<FoalSyncCheckpoint>lambdaQuery()
            .eq(FoalSyncCheckpoint::getSyncType, "PRODUCT").last("limit 1"));
        StoreWorkbenchModels.CatalogResponse response = new StoreWorkbenchModels.CatalogResponse();
        response.setSource("FOAL");
        response.setRealtime(false);
        response.setItems(List.of());
        if (checkpoint == null || checkpoint.getLastSuccessTime() == null) {
            response.setMessage("FOAL 车型目录尚未成功同步");
            return response;
        }
        response.setSnapshotAt(checkpoint.getLastSuccessTime());
        List<FoalExternalMapping> mappings = mappingMapper.selectList(Wrappers.<FoalExternalMapping>lambdaQuery()
            .eq(FoalExternalMapping::getMappingType, "PRODUCT")
            .eq(FoalExternalMapping::getOwnerSystem, "NEW")
            .orderByAsc(FoalExternalMapping::getMappingId));
        List<StoreWorkbenchModels.CatalogItem> items = new ArrayList<>();
        for (FoalExternalMapping mapping : mappings) {
            StoreWorkbenchModels.CatalogItem item = parseFoalProduct(mapping);
            if (item != null) {
                items.add(item);
            }
        }
        response.setItems(items);
        if (items.isEmpty()) {
            response.setMessage("FOAL 车型目录没有可售且在本地映射的商品");
        }
        return response;
    }

    private StoreWorkbenchModels.CatalogItem parseFoalProduct(FoalExternalMapping mapping) {
        Long goodsId = numericId(mapping.getInternalId());
        if (goodsId == null || StringUtils.isBlank(mapping.getPayloadData())) {
            return null;
        }
        MallGoods local = goodsMapper.selectById(goodsId);
        if (local == null || !GoodsStatusEnum.ON_SHELF.getCode().equals(local.getStatus())) {
            return null;
        }
        try {
            JsonNode root = jsonMapper.readTree(mapping.getPayloadData());
            if (root == null || !root.isObject()) return null;
            StoreWorkbenchModels.CatalogItem item = new StoreWorkbenchModels.CatalogItem();
            item.setGoodsId(goodsId);
            item.setModelNameZh(firstText(root, "nameZh", "name", "modelName", "productName"));
            item.setModelNameEs(firstText(root, "nameEs", "name", "modelName", "productName"));
            item.setModelNameEn(firstText(root, "nameEn", "name", "modelName", "productName"));
            item.setModel(firstText(root, "model", "skuName"));
            item.setConfiguration(firstText(root, "configuration", "config", "description", "descriptionEs"));
            item.setColors(colors(root));
            BigDecimal price = decimal(root, "price", "salePrice", "taxInclusivePrice", "priceTaxIncluded");
            item.setPrice(price != null ? price : local.getPrice());
            BigDecimal minDown = decimal(root, "minDownPayment", "minDownPaymentAmount", "downPayment");
            item.setMinDownPayment(minDown != null ? minDown : local.getMinDownPayment());
            item.setCurrency(StringUtils.blankToDefault(firstText(root, "currency"), local.getCurrency()));
            item.setSource("FOAL");
            item.setRealtime(false);
            item.setSnapshotAt(null);
            return item;
        } catch (RuntimeException exception) {
            return null;
        }
    }

    private List<String> colors(JsonNode root) {
        List<String> colors = new ArrayList<>();
        for (String field : List.of("colors", "colorOptions", "availableColors")) {
            JsonNode node = root.get(field);
            if (node == null || node.isNull()) continue;
            if (node.isArray()) {
                for (JsonNode color : node) {
                    String text = color.isValueNode() ? color.asText()
                        : firstText(color, "name", "color", "value");
                    if (StringUtils.isNotBlank(text) && !colors.contains(text)) colors.add(text);
                }
            } else if (node.isTextual() && StringUtils.isNotBlank(node.asText())) {
                for (String part : node.asText().split("[,，/]")) {
                    if (StringUtils.isNotBlank(part) && !colors.contains(part.trim())) colors.add(part.trim());
                }
            }
        }
        return colors;
    }

    private String firstText(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode node = root.get(field);
            if (node != null && node.isValueNode() && !node.isNull() && StringUtils.isNotBlank(node.asText())) {
                return node.asText().trim();
            }
        }
        return null;
    }

    private BigDecimal decimal(JsonNode root, String... fields) {
        for (String field : fields) {
            JsonNode node = root.get(field);
            if (node != null && node.isNumber()) {
                return node.decimalValue();
            }
            if (node != null && node.isTextual()) {
                try {
                    return new BigDecimal(node.asText().trim());
                } catch (NumberFormatException ignored) {
                    // continue next field
                }
            }
        }
        return null;
    }

    private Long numericId(String value) {
        if (StringUtils.isBlank(value)) return null;
        try {
            return Long.valueOf(value.trim());
        } catch (NumberFormatException exception) {
            return null;
        }
    }
}
