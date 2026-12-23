package com.folypay.credit.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.credit.domain.CreditLine;
import com.folypay.credit.domain.CreditLineLog;
import com.folypay.credit.domain.bo.CreditLineBo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.enums.CreditLineChangeTypeEnum;
import com.folypay.credit.enums.CreditLineStatusEnum;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditLineService;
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
    private final IBizStatusLogService bizStatusLogService;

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
        if (CreditLineStatusEnum.FROZEN.getCode().equals(line.getBizStatus())) {
            return;
        }
        if (StringUtils.notEquals(CreditLineStatusEnum.NORMAL.getCode(), line.getBizStatus())) {
            throw new ServiceException("当前额度状态不允许冻结:" + line.getBizStatus());
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setBizStatus(CreditLineStatusEnum.FROZEN.getCode());
        update.setVersion(line.getVersion());
        if (lineMapper.updateById(update) == 0) {
            throw new ServiceException("额度冻结失败,额度已被并发变更");
        }
        recordLog(line, update, CreditLineChangeTypeEnum.FREEZE, BigDecimal.ZERO, reason, null, null);
        bizStatusLogService.recordTransition("CREDIT_LINE", lineId, String.valueOf(lineId),
            null, null, line.getBizStatus(), update.getBizStatus(), "LINE_FREEZE", currentOperator(), null, null);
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
        if (CreditLineStatusEnum.NORMAL.getCode().equals(line.getBizStatus())) {
            return;
        }
        if (StringUtils.notEquals(CreditLineStatusEnum.FROZEN.getCode(), line.getBizStatus())) {
            throw new ServiceException("当前额度状态不允许解冻:" + line.getBizStatus());
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setBizStatus(CreditLineStatusEnum.NORMAL.getCode());
        update.setVersion(line.getVersion());
        if (lineMapper.updateById(update) == 0) {
            throw new ServiceException("额度解冻失败,额度已被并发变更");
        }
        recordLog(line, update, CreditLineChangeTypeEnum.UNFREEZE, BigDecimal.ZERO, reason, null, null);
        bizStatusLogService.recordTransition("CREDIT_LINE", lineId, String.valueOf(lineId),
            null, null, line.getBizStatus(), update.getBizStatus(), "LINE_UNFREEZE", currentOperator(), null, null);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void adjustTotal(Long lineId, BigDecimal targetTotal, String reason, String refType, String refNo) {
        CreditLine line = lineMapper.selectById(lineId);
        if (line == null) {
            throw new ServiceException("额度账户不存在");
        }
        if (targetTotal == null || targetTotal.compareTo(BigDecimal.ZERO) < 0
            || targetTotal.compareTo(line.getUsedAmount()) < 0) {
            throw new ServiceException("目标总额度不能小于已用额度或小于零");
        }
        if (targetTotal.compareTo(line.getTotalAmount()) == 0) {
            return;
        }
        CreditLine update = new CreditLine();
        update.setLineId(lineId);
        update.setTotalAmount(targetTotal);
        update.setAvailableAmount(targetTotal.subtract(line.getUsedAmount()));
        update.setVersion(line.getVersion());
        if (lineMapper.updateById(update) == 0) {
            throw new ServiceException("额度调整失败,额度已被并发变更,请重试");
        }
        recordLog(line, update, CreditLineChangeTypeEnum.ADJUST, targetTotal.subtract(line.getTotalAmount()),
            reason, refType, refNo);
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
        log.setOperator(currentOperator());
        lineLogMapper.insert(log);
    }

    private String currentOperator() {
        try {
            String username = LoginHelper.getUsername();
            return StringUtils.isBlank(username) ? "system" : username;
        } catch (RuntimeException exception) {
            return "system";
        }
    }

}
