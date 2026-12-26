package com.folypay.risk.support;

import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.risk.domain.RiskDecision;
import com.folypay.risk.domain.bo.RiskDecisionBo;
import com.folypay.risk.domain.vo.RiskDecisionVo;
import com.folypay.risk.enums.FinalFlag;
import com.folypay.risk.enums.ProcessStatus;
import com.folypay.risk.service.IRiskDecisionService;
import org.springframework.beans.BeanUtils;
import org.springframework.dao.DuplicateKeyException;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 模拟数据库唯一约束与条件更新的线程安全决策 Service 替身。
 */
public class InMemoryRiskDecisionService implements IRiskDecisionService {

    private final Map<String, RiskDecision> decisions = new LinkedHashMap<>();
    private final AtomicLong ids = new AtomicLong(1000);
    private final CountDownLatch startAttempts;
    private int insertAttempts;
    private int successfulStarts;
    private int finalWrites;

    public InMemoryRiskDecisionService() {
        this(0);
    }

    public InMemoryRiskDecisionService(int expectedStartAttempts) {
        this.startAttempts = new CountDownLatch(expectedStartAttempts);
    }

    @Override
    public RiskDecision queryByRequest(String sceneCode, String requestId) {
        synchronized (decisions) {
            return copy(decisions.get(key(sceneCode, requestId)));
        }
    }

    @Override
    public RiskDecision queryEntityById(Long decisionId) {
        synchronized (decisions) {
            return decisions.values().stream()
                .filter(item -> item.getDecisionId().equals(decisionId))
                .findFirst().map(InMemoryRiskDecisionService::copy).orElse(null);
        }
    }

    @Override
    public RiskDecision queryLatestByOriginalDecisionId(Long originalDecisionId) {
        synchronized (decisions) {
            return decisions.values().stream()
                .filter(item -> java.util.Objects.equals(item.getOriginalDecisionId(), originalDecisionId))
                .max(java.util.Comparator.comparing(RiskDecision::getDecisionId))
                .map(InMemoryRiskDecisionService::copy).orElse(null);
        }
    }

    @Override
    public Boolean insertDecision(RiskDecision decision) {
        synchronized (decisions) {
            insertAttempts++;
            String key = key(decision.getSceneCode(), decision.getRequestId());
            if (decisions.containsKey(key)) {
                throw new DuplicateKeyException("uk_risk_decision_request");
            }
            if (decision.getDecisionId() == null) {
                decision.setDecisionId(ids.incrementAndGet());
            }
            decisions.put(key, copy(decision));
            return true;
        }
    }

    @Override
    public Boolean startAttempt(Long decisionId, LocalDateTime startTime, LocalDateTime recoverableBefore) {
        startAttempts.countDown();
        synchronized (decisions) {
            RiskDecision stored = byId(decisionId);
            if (stored == null || !FinalFlag.N.getCode().equals(stored.getFinalFlag())) {
                return false;
            }
            boolean startable = ProcessStatus.PENDING.getCode().equals(stored.getProcessStatus())
                || ProcessStatus.FAIL.getCode().equals(stored.getProcessStatus())
                || ProcessStatus.WAITING_DATA.getCode().equals(stored.getProcessStatus())
                || (ProcessStatus.PROCESSING.getCode().equals(stored.getProcessStatus())
                && (stored.getStartTime() == null || stored.getStartTime().isBefore(recoverableBefore)));
            if (!startable) {
                return false;
            }
            stored.setProcessStatus(ProcessStatus.PROCESSING.getCode());
            stored.setRiskResult("");
            stored.setAttemptNo(stored.getAttemptNo() + 1);
            stored.setStartTime(startTime);
            stored.setEndTime(null);
            stored.setErrorCode("");
            stored.setErrorMsg("");
            successfulStarts++;
            return true;
        }
    }

    @Override
    public Boolean completeAttempt(RiskDecision decision) {
        synchronized (decisions) {
            RiskDecision stored = byId(decision.getDecisionId());
            if (stored == null || !stored.getAttemptNo().equals(decision.getAttemptNo())
                || !ProcessStatus.PROCESSING.getCode().equals(stored.getProcessStatus())
                || !FinalFlag.N.getCode().equals(stored.getFinalFlag())) {
                return false;
            }
            decisions.put(key(stored.getSceneCode(), stored.getRequestId()), copy(decision));
            if (FinalFlag.Y.getCode().equals(decision.getFinalFlag())) {
                finalWrites++;
            }
            return true;
        }
    }

    @Override
    public Boolean startManualReview(Long decisionId, Integer attemptNo) {
        synchronized (decisions) {
            RiskDecision stored = byId(decisionId);
            if (stored == null || !stored.getAttemptNo().equals(attemptNo)
                || !ProcessStatus.SUCCESS.getCode().equals(stored.getProcessStatus())
                || !List.of("MANUAL", "SUPPLEMENT").contains(stored.getRiskResult())
                || !FinalFlag.N.getCode().equals(stored.getFinalFlag())) {
                return false;
            }
            stored.setProcessStatus(ProcessStatus.PROCESSING.getCode());
            return true;
        }
    }

    @Override
    public Boolean requestSupplement(Long decisionId, Integer attemptNo) {
        synchronized (decisions) {
            RiskDecision stored = byId(decisionId);
            if (stored == null || !stored.getAttemptNo().equals(attemptNo)
                || !ProcessStatus.SUCCESS.getCode().equals(stored.getProcessStatus())
                || !List.of("MANUAL", "SUPPLEMENT").contains(stored.getRiskResult())
                || !FinalFlag.N.getCode().equals(stored.getFinalFlag())) {
                return false;
            }
            stored.setRiskResult("SUPPLEMENT");
            return true;
        }
    }

    @Override
    public Boolean failAttempt(Long decisionId, Integer attemptNo, String errorCode, String errorMessage, Long costTime) {
        synchronized (decisions) {
            RiskDecision stored = byId(decisionId);
            if (stored == null || !stored.getAttemptNo().equals(attemptNo)
                || !ProcessStatus.PROCESSING.getCode().equals(stored.getProcessStatus())
                || !FinalFlag.N.getCode().equals(stored.getFinalFlag())) {
                return false;
            }
            stored.setProcessStatus(ProcessStatus.FAIL.getCode());
            stored.setRiskResult("");
            stored.setFinalFlag(FinalFlag.N.getCode());
            stored.setErrorCode(errorCode);
            stored.setErrorMsg(errorMessage);
            stored.setEndTime(LocalDateTime.now());
            stored.setCostTime(costTime);
            return true;
        }
    }

    /** 测试直接构造历史处理中快照，不经过应用状态机。 */
    public void replaceForTest(RiskDecision decision) {
        synchronized (decisions) {
            decisions.put(key(decision.getSceneCode(), decision.getRequestId()), copy(decision));
        }
    }

    public int decisionCount() {
        synchronized (decisions) {
            return decisions.size();
        }
    }

    public int finalDecisionCount() {
        synchronized (decisions) {
            return (int) decisions.values().stream()
                .filter(item -> FinalFlag.Y.getCode().equals(item.getFinalFlag())).count();
        }
    }

    public synchronized int insertAttempts() {
        return insertAttempts;
    }

    public synchronized int successfulStarts() {
        return successfulStarts;
    }

    public synchronized int finalWrites() {
        return finalWrites;
    }

    public boolean awaitStartAttempts() throws InterruptedException {
        return startAttempts.await(10, TimeUnit.SECONDS);
    }

    private RiskDecision byId(Long decisionId) {
        return decisions.values().stream().filter(item -> item.getDecisionId().equals(decisionId)).findFirst().orElse(null);
    }

    private static String key(String sceneCode, String requestId) {
        return sceneCode + "\0" + requestId;
    }

    private static RiskDecision copy(RiskDecision source) {
        if (source == null) {
            return null;
        }
        RiskDecision target = new RiskDecision();
        BeanUtils.copyProperties(source, target);
        return target;
    }

    @Override
    public RiskDecisionVo queryById(Long decisionId) {
        throw new UnsupportedOperationException();
    }

    @Override
    public PageResult<RiskDecisionVo> queryPageList(RiskDecisionBo bo, PageQuery pageQuery) {
        throw new UnsupportedOperationException();
    }

    @Override
    public List<RiskDecisionVo> queryList(RiskDecisionBo bo) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Boolean insertByBo(RiskDecisionBo bo) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Boolean updateByBo(RiskDecisionBo bo) {
        throw new UnsupportedOperationException();
    }

    @Override
    public Boolean deleteWithValidByIds(Collection<Long> ids, Boolean isValid) {
        throw new UnsupportedOperationException();
    }
}
