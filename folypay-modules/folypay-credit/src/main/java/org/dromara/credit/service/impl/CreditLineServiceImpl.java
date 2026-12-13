package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.common.core.domain.PageResult;
import org.dromara.common.core.exception.ServiceException;
import org.dromara.common.mybatis.core.page.PageQuery;
import org.dromara.common.mybatis.core.query.QueryBuilder;
import org.dromara.common.core.utils.StringUtils;
import org.dromara.credit.domain.CreditLine;
import org.dromara.credit.domain.CreditLineLog;
import org.dromara.credit.domain.bo.CreditLineBo;
import org.dromara.credit.domain.vo.CreditLineVo;
import org.dromara.credit.enums.CreditLineChangeTypeEnum;
import org.dromara.credit.enums.CreditLineStatusEnum;
import org.dromara.credit.mapper.CreditLineLogMapper;
import org.dromara.credit.mapper.CreditLineMapper;
import org.dromara.credit.service.ICreditLineService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/**
 * 额度账户 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
public class CreditLineServiceImpl extends ServiceImpl<CreditLineMapper, CreditLine> implements ICreditLineService {

    private final CreditLineMapper lineMapper;
    private final CreditLineLogMapper lineLogMapper;

    /**
     * select line by id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditLineVo selectLineById(Long lineId) {
        return lineMapper.selectVoById(lineId);
    }

    /**
     * select line by contract id
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public CreditLineVo selectLineByContractId(Long creditContractId) {
        return lineMapper.selectVoOne(QueryBuilder.lambda(CreditLine.class)
            .eq(CreditLine::getCreditContractId, creditContractId).build());
    }

    /**
     * select page line list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<CreditLineVo> selectPageLineList(CreditLineBo bo, PageQuery pageQuery) {
        LambdaQueryWrapper<CreditLine> lqw = QueryBuilder.lambda(CreditLine.class)
            .eqIfPresent(CreditLine::getCustomerId, bo.getCustomerId())
            .eqIfPresent(CreditLine::getCreditContractId, bo.getCreditContractId())
            .eqIfText(CreditLine::getBizStatus, bo.getBizStatus())
            .orderByAsc(CreditLine::getLineId)
            .build();
        Page<CreditLineVo> page = lineMapper.selectVoPage(pageQuery.build(), lqw);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * occupy
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void occupy(Long lineId, BigDecimal amount, String reason, String refType, String refNo) {
        CreditLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        if (StringUtils.notEquals(CreditLineStatusEnum.NORMAL.getCode(), line.getBizStatus())) {
            throw new ServiceException("额度状态不可用,当前状态:" + line.getBizStatus());
        }
        if (line.getAvailableAmount().compareTo(amount) < 0) {
            throw new ServiceException("可用额度不足");
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setUsedAmount(line.getUsedAmount().add(amount));
        update.setAvailableAmount(line.getAvailableAmount().subtract(amount));
        update.setVersion(line.getVersion());
        int rows = lineMapper.updateById(update);
        if (rows == 0) {
            throw new ServiceException("额度占用失败,额度已被并发变更,请重试");
        }
        recordLog(line, update, CreditLineChangeTypeEnum.OCCUPY, amount, reason, refType, refNo);
    }

    /**
     * release
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void release(Long lineId, BigDecimal amount, String reason, String refType, String refNo) {
        CreditLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setUsedAmount(line.getUsedAmount().subtract(amount));
        update.setAvailableAmount(line.getAvailableAmount().add(amount));
        update.setVersion(line.getVersion());
        int rows = lineMapper.updateById(update);
        if (rows == 0) {
            throw new ServiceException("额度释放失败,额度已被并发变更,请重试");
        }
        recordLog(line, update, CreditLineChangeTypeEnum.RELEASE, amount, reason, refType, refNo);
    }

    /**
     * freeze
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void freeze(Long lineId, String reason) {
        CreditLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setBizStatus(CreditLineStatusEnum.FROZEN.getCode());
        update.setVersion(line.getVersion());
        lineMapper.updateById(update);
        recordLog(line, update, CreditLineChangeTypeEnum.FREEZE, BigDecimal.ZERO, reason, null, null);
    }

    /**
     * unfreeze
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void unfreeze(Long lineId, String reason) {
        CreditLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
        update.setVersion(line.getVersion());
        lineMapper.updateById(update);
        recordLog(line, update, CreditLineChangeTypeEnum.UNFREEZE, BigDecimal.ZERO, reason, null, null);
    }

    /**
     * 记录额度变动流水(含变动前后快照与变更原因)
     */
    private void recordLog(CreditLine before, CreditLine after, CreditLineChangeTypeEnum type,
                           BigDecimal amount, String reason, String refType, String refNo) {
        CreditLineLog log = new CreditLineLog();
        log.setLineId(before.getLineId());
        log.setChangeType(type.getCode());
        log.setChangeAmount(amount);
        log.setBeforeTotal(before.getTotalAmount());
        log.setAfterTotal(after.getTotalAmount() != null ? after.getTotalAmount() : before.getTotalAmount());
        log.setBeforeUsed(before.getUsedAmount());
        log.setAfterUsed(after.getUsedAmount() != null ? after.getUsedAmount() : before.getUsedAmount());
        log.setBeforeAvailable(before.getAvailableAmount());
        log.setAfterAvailable(after.getAvailableAmount() != null ? after.getAvailableAmount() : before.getAvailableAmount());
        log.setBeforeFrozen(before.getFrozenAmount());
        log.setAfterFrozen(after.getFrozenAmount() != null ? after.getFrozenAmount() : before.getFrozenAmount());
        log.setChangeReason(reason);
        log.setRefType(refType);
        log.setRefNo(refNo);
        log.setOperator("system");
        lineLogMapper.insert(log);
    }

}
