package com.folypay.mall.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.mapper.LambdaCrudChainWrapper;
import com.folypay.mall.domain.MallPromotion;
import com.folypay.mall.domain.MallPromotionGoods;
import com.folypay.mall.domain.bo.MallPromotionBo;
import com.folypay.mall.domain.vo.MallPromotionGoodsVo;
import com.folypay.mall.domain.vo.MallPromotionVo;
import com.folypay.mall.enums.EnableStatusEnum;
import com.folypay.mall.mapper.MallPromotionGoodsMapper;
import com.folypay.mall.mapper.MallPromotionMapper;
import com.folypay.mall.service.impl.MallPromotionServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 促销活动单元测试(时间校验/进行中判断)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@ExtendWith(MockitoExtension.class)
class MallPromotionServiceImplTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 13, 12, 0);

    @Mock
    private MallPromotionMapper promotionMapper;

    @Mock
    private MallPromotionGoodsMapper promotionGoodsMapper;

    @InjectMocks
    private MallPromotionServiceImpl promotionService;

    private MallPromotionBo validBo() {
        MallPromotionBo bo = new MallPromotionBo();
        bo.setTitleEs("Buen Fin");
        bo.setCoverOssId(100L);
        bo.setStartTime(LocalDateTime.of(2026, 12, 1, 0, 0));
        bo.setEndTime(LocalDateTime.of(2026, 12, 31, 23, 59));
        return bo;
    }

    @Test
    void testOngoing_WhenNotStarted_ThenFalse() {
        assertFalse(MallPromotionServiceImpl.isOngoing(EnableStatusEnum.ENABLE.getCode(),
            NOW.plusDays(1), NOW.plusDays(2), NOW));
    }

    @Test
    void testOngoing_WhenInProgress_ThenTrue() {
        assertTrue(MallPromotionServiceImpl.isOngoing(EnableStatusEnum.ENABLE.getCode(),
            NOW.minusDays(1), NOW.plusDays(1), NOW));
    }

    @Test
    void testOngoing_WhenEnded_ThenFalse() {
        assertFalse(MallPromotionServiceImpl.isOngoing(EnableStatusEnum.ENABLE.getCode(),
            NOW.minusDays(2), NOW.minusDays(1), NOW));
    }

    @Test
    void testOngoing_WhenDisabled_ThenFalse() {
        assertFalse(MallPromotionServiceImpl.isOngoing(EnableStatusEnum.DISABLE.getCode(),
            NOW.minusDays(1), NOW.plusDays(1), NOW));
    }

    @Test
    void testValidPromotion_WhenEndBeforeStart_ThenReject() {
        MallPromotionBo bo = validBo();
        bo.setEndTime(bo.getStartTime().minusMinutes(1));
        ServiceException ex = assertThrows(ServiceException.class, () -> promotionService.insertByBo(bo));
        assertEquals("活动结束时间必须晚于开始时间", ex.getMessage());
        verify(promotionMapper, never()).insert(any(MallPromotion.class));
    }

    @Test
    void testValidPromotion_WhenTitleMissing_ThenReject() {
        MallPromotionBo bo = validBo();
        bo.setTitleEs("");
        ServiceException ex = assertThrows(ServiceException.class, () -> promotionService.insertByBo(bo));
        assertEquals("西班牙语活动标题不能为空", ex.getMessage());
    }

    @Test
    void testValidPromotion_WhenCoverMissing_ThenReject() {
        MallPromotionBo bo = validBo();
        bo.setCoverOssId(null);
        ServiceException ex = assertThrows(ServiceException.class, () -> promotionService.insertByBo(bo));
        assertEquals("活动封面图不能为空", ex.getMessage());
    }

    @Test
    void testQueryOngoing_OnlyReturnsInProgress() {
        // 使用远离当前日期的时间,避免测试结果随运行时刻变化
        MallPromotionVo notStarted = ongoing(2099, 1, 1, 2099, 1, 2);
        MallPromotionVo ended = ongoing(2000, 1, 1, 2000, 1, 2);
        when(promotionMapper.selectVoList(any(Wrapper.class))).thenReturn(List.of(notStarted, ended));

        List<MallPromotionVo> result = promotionService.queryOngoingList();

        assertTrue(result.isEmpty());
        verify(promotionMapper).selectVoList(any(Wrapper.class));
    }

    private MallPromotionVo ongoing(int startYear, int startMonth, int startDay, int endYear, int endMonth, int endDay) {
        MallPromotionVo vo = new MallPromotionVo();
        vo.setStatus(EnableStatusEnum.ENABLE.getCode());
        vo.setStartTime(LocalDateTime.of(startYear, startMonth, startDay, 0, 0));
        vo.setEndTime(LocalDateTime.of(endYear, endMonth, endDay, 23, 59));
        return vo;
    }

}
