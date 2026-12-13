package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.TableInfoHelper;
import com.folypay.mall.domain.MallBanner;
import com.folypay.mall.domain.vo.MallBannerVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallBannerMapper;
import org.apache.ibatis.builder.MapperBuilderAssistant;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 轮播图单元测试(启用轮播图的查询条件与排序)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallBannerServiceImplTest {

    @BeforeAll
    static void initTableInfo() {
        // 查询条件按实体字段解析列名,需要先初始化表元数据
        TableInfoHelper.initTableInfo(new MapperBuilderAssistant(new MybatisConfiguration(), ""), MallBanner.class);
    }

    @Mock
    private MallBannerMapper bannerMapper;

    @InjectMocks
    private MallBannerServiceImpl bannerService;

    @Test
    @SuppressWarnings("unchecked")
    void testQueryEnabledList_FiltersEnabledAndOrdersBySort() {
        when(bannerMapper.selectVoList(any(LambdaQueryWrapper.class))).thenReturn(List.of(new MallBannerVo()));

        List<MallBannerVo> result = bannerService.queryEnabledList();

        assertEquals(1, result.size());
        ArgumentCaptor<LambdaQueryWrapper<MallBanner>> captor = ArgumentCaptor.forClass(LambdaQueryWrapper.class);
        verify(bannerMapper).selectVoList(captor.capture());
        LambdaQueryWrapper<MallBanner> wrapper = captor.getValue();
        String sql = wrapper.getSqlSegment();
        assertTrue(sql.contains("status"), "应按状态过滤: " + sql);
        assertTrue(sql.contains("ORDER BY sort_order ASC"), "应按显示顺序升序: " + sql);
        assertTrue(wrapper.getParamNameValuePairs().containsValue(EnableStatusEnum.ENABLE.getCode()),
            "应只查询启用状态");
    }

}
