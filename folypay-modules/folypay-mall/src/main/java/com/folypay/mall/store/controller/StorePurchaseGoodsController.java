package com.folypay.mall.store.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.mall.domain.MallGoods;
import com.folypay.mall.mapper.MallGoodsMapper;
import com.folypay.mall.purchase.domain.vo.StoreGoodsOptionVo;
import com.folypay.mall.store.service.StoreAccessService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** 到店成交流程的在售商品选项，避免员工输入雪花商品ID。 */
@RestController
@RequestMapping("/store/workbench/purchase-goods")
@SaCheckLogin
@RequiredArgsConstructor
public class StorePurchaseGoodsController extends BaseController {
    private final StoreAccessService accessService;
    private final MallGoodsMapper goodsMapper;

    @GetMapping("/options")
    public R<List<StoreGoodsOptionVo>> options() {
        accessService.require("store:order:create");
        List<StoreGoodsOptionVo> goods = goodsMapper.selectList(Wrappers.<MallGoods>lambdaQuery()
                .eq(MallGoods::getStatus, "ON_SHELF")
                .gt(MallGoods::getStockQuantity, 0)
                .orderByAsc(MallGoods::getSortOrder)
                .orderByDesc(MallGoods::getGoodsId)
                .last("limit 200"))
            .stream().map(item -> {
                StoreGoodsOptionVo vo = new StoreGoodsOptionVo();
                vo.setGoodsId(item.getGoodsId());
                vo.setGoodsCode(item.getGoodsCode());
                vo.setBrand(item.getBrand());
                vo.setNameEs(item.getNameEs());
                vo.setNameZh(item.getNameZh());
                vo.setNameEn(item.getNameEn());
                vo.setPrice(item.getPrice());
                vo.setStockQuantity(item.getStockQuantity());
                return vo;
            }).toList();
        return R.ok(goods);
    }
}
