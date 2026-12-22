//package com.folypay.risk.service;
//
//import cn.dev33.satoken.SaManager;
//import cn.dev33.satoken.exception.NotLoginException;
//import cn.dev33.satoken.interceptor.SaInterceptor;
//import cn.dev33.satoken.spring.SaTokenContextForSpringInJakartaServlet;
//import com.baomidou.mybatisplus.core.toolkit.Wrappers;
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.credit.api.domain.apply.ApplyHeader;
//import com.folypay.credit.api.domain.apply.ApplyInfo;
//import com.folypay.credit.api.domain.apply.BuroInfo;
//import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.credit.api.domain.apply.RemoteApplyResult;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.domain.RepayApply;
//import com.folypay.credit.domain.RepaySchedule;
//import com.folypay.credit.domain.bo.LoanApplyBo;
//import com.folypay.credit.domain.bo.RepayApplyBo;
//import com.folypay.credit.mapper.CreditApplyMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditOutboxEventMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayApplyMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.service.impl.CreditIntakeServiceImpl;
//import com.folypay.credit.service.impl.CreditRiskDecisionService;
//import com.folypay.credit.service.impl.CreditRiskEventDeliveryService;
//import com.folypay.credit.service.impl.LoanApplyServiceImpl;
//import com.folypay.credit.service.impl.RepayApplyServiceImpl;
//import com.folypay.credit.service.impl.RepayScheduleServiceImpl;
//import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
//import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
//import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
//import com.folypay.risk.controller.RiskDecisionController;
//import com.folypay.risk.domain.RiskAction;
//import com.folypay.risk.domain.RiskAlert;
//import com.folypay.risk.domain.RiskBehaviorView;
//import com.folypay.risk.domain.RiskDecision;
//import com.folypay.risk.domain.RiskReviewTask;
//import com.folypay.risk.domain.vo.RiskDecisionDetailVo;
//import com.folypay.risk.event.RiskActionApplicationService;
//import com.folypay.risk.event.RiskEventInboundService;
//import com.folypay.risk.mapper.RiskActionMapper;
//import com.folypay.risk.mapper.RiskAlertMapper;
//import com.folypay.risk.mapper.RiskBehaviorViewMapper;
//import com.folypay.risk.mapper.RiskDecisionMapper;
//import com.folypay.risk.mapper.RiskReviewTaskMapper;
//import com.folypay.risk.service.impl.RiskDecisionServiceImpl;
//import com.folypay.risk.support.DecisionTestFixture;
//import com.folypay.risk.support.H2EntitySchema;
//import com.folypay.risk.support.OfflineCreditRiskTestConfig;
//import com.folypay.risk.support.OfflineDecisionAssetFixture;
//import org.junit.jupiter.api.BeforeAll;
//import org.junit.jupiter.api.BeforeEach;
//import org.junit.jupiter.api.DisplayName;
//import org.junit.jupiter.api.Test;
//import org.springframework.aop.support.AopUtils;
//import org.springframework.beans.factory.annotation.Autowired;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.test.context.TestPropertySource;
//import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.test.web.servlet.MockMvc;
//import org.springframework.test.web.servlet.setup.MockMvcBuilders;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.math.BigDecimal;
//import java.time.LocalDateTime;
//import java.util.List;
//
//import static org.junit.jupiter.api.Assertions.assertAll;
//import static org.junit.jupiter.api.Assertions.assertEquals;
//import static org.junit.jupiter.api.Assertions.assertFalse;
//import static org.junit.jupiter.api.Assertions.assertNotEquals;
//import static org.junit.jupiter.api.Assertions.assertNotNull;
//import static org.junit.jupiter.api.Assertions.assertThrows;
//import static org.junit.jupiter.api.Assertions.assertTrue;
//import static org.mockito.Mockito.mock;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
//import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
//
///** OpenSpec 10.1、10.2、10.4 的 H2 离线集成验收。 */
//@SpringJUnitConfig(OfflineCreditRiskTestConfig.class)
//@TestPropertySource(properties = {
//    "liteflow.enable=true", "liteflow.rule-source=classpath:liteflow/credit-chain.el.xml",
//    "liteflow.print-banner=false", "liteflow.print-execution-log=false"
//})
//@DisplayName("credit-risk 离线端到端验收")
//class CreditRiskOfflineAcceptanceTest {
//
//    @Autowired
//    private DataSource dataSource;
//    @Autowired
//    private JdbcTemplate jdbcTemplate;
//    @Autowired
//    private JsonMapper jsonMapper;
//    @Autowired
//    private CreditProductMapper productMapper;
//    @Autowired
//    private CreditApplyMapper creditApplyMapper;
//    @Autowired
//    private CreditContractMapper creditContractMapper;
//    @Autowired
//    private CreditLineMapper creditLineMapper;
//    @Autowired
//    private CreditOutboxEventMapper creditOutboxMapper;
//    @Autowired
//    private LoanApplyMapper loanApplyMapper;
//    @Autowired
//    private LoanContractMapper loanContractMapper;
//    @Autowired
//    private RepayApplyMapper repayApplyMapper;
//    @Autowired
//    private RepayScheduleMapper repayScheduleMapper;
//    @Autowired
//    private RiskDecisionMapper riskDecisionMapper;
//    @Autowired
//    private RiskReviewTaskMapper reviewTaskMapper;
//    @Autowired
//    private RiskBehaviorViewMapper behaviorViewMapper;
//    @Autowired
//    private RiskAlertMapper alertMapper;
//    @Autowired
//    private RiskActionMapper riskActionMapper;
//    @Autowired
//    private CreditIntakeServiceImpl intakeService;
//    @Autowired
//    private CreditRiskDecisionService creditDecisionService;
//    @Autowired
//    private CreditRiskEventDeliveryService eventDeliveryService;
//    @Autowired
//    private LoanApplyServiceImpl loanApplyService;
//    @Autowired
//    private RepayApplyServiceImpl repayApplyService;
//    @Autowired
//    private RepayScheduleServiceImpl repayScheduleService;
//    @Autowired
//    private RiskActionApplicationService riskActionService;
//    @Autowired
//    private RiskEventInboundService riskEventInboundService;
//    @Autowired
//    private DecisionApplicationService decisionApplicationService;
//    @Autowired
//    private DecisionEvidenceQueryService evidenceQueryService;
//    @Autowired
//    private DecisionArchiveService archiveService;
//    @Autowired
//    private RiskDecisionServiceImpl riskDecisionService;
//    @Autowired
//    private IRiskReviewTaskService reviewTaskService;
//    @Autowired
//    private OfflineCreditRiskTestConfig.ControlledRemoteRiskService remoteRiskService;
//    @Autowired
//    private OfflineCreditRiskTestConfig.ControlledRemoteCreditService remoteCreditService;
//    @Autowired
//    private OfflineCreditRiskTestConfig.FaultInjectingCreditApplyService creditApplyService;
//    @Autowired
//    private OfflineDecisionAssetFixture assetFixture;
//
//    @BeforeAll
//    static void initializeSaToken() {
//        SaManager.setSaTokenContext(new SaTokenContextForSpringInJakartaServlet());
//    }
//
//    @BeforeEach
//    void setUp() throws Exception {
//        H2EntitySchema.reset(dataSource);
//        assetFixture.seedLifecycleAssets();
//        remoteRiskService.reset();
//        remoteCreditService.reset();
//        assertTrue(AopUtils.isAopProxy(riskEventInboundService), "风险事件接收必须使用独立事务代理");
//        ReflectionTestUtils.setField(riskActionService, "remoteCreditService", remoteCreditService);
//    }
//
//    @Test
//    @DisplayName("10.1/10.2 进件授信、用信放款、还款逾期、预警处置及重复事件和处置超时恢复")
//    void shouldCompleteLifecycleAndRecoverDuplicateEventAndActionTimeout() {
//        seedProduct();
//        RemoteApplyResult accepted = intakeService.applyCredit(intakeMessage("SEQ-E2E-1"));
//        CreditApply creditApply = creditApplyMapper.selectById(accepted.getApplyId());
//        String riskDebug = jdbcTemplate.queryForList("SELECT process_status, risk_result, error_code, error_msg "
//            + "FROM risk_decision").toString() + jdbcTemplate.queryForList(
//            "SELECT publish_status, last_error, result_payload FROM credit_outbox_event").toString();
//
//        assertAll(
//            () -> assertEquals("ACCEPTED", accepted.getStatus()),
//            () -> assertEquals("EFFECTIVE", creditApply.getBizStatus(), riskDebug),
//            () -> assertEquals("SUCCESS", creditApply.getProcessStatus(), riskDebug),
//            () -> assertEquals("PASS", creditApply.getRiskResult(), riskDebug),
//            () -> assertEquals("Y", creditApply.getRiskFinalFlag()),
//            () -> assertNotNull(creditApply.getRiskDecisionId())
//        );
//        RiskDecision creditDecision = riskDecisionMapper.selectById(creditApply.getRiskDecisionId());
//        assertDecisionEvidence(creditApply.getApplyNo(), creditDecision);
//        CreditContract creditContract = creditContractMapper.selectOne(Wrappers.<CreditContract>lambdaQuery()
//            .eq(CreditContract::getApplyId, creditApply.getApplyId()));
//        CreditLine creditLine = creditLineMapper.selectOne(Wrappers.<CreditLine>lambdaQuery()
//            .eq(CreditLine::getCreditContractId, creditContract.getContractId()));
//        assertAll(
//            () -> assertEquals("EFFECTIVE", creditContract.getBizStatus()),
//            () -> assertEquals("NORMAL", creditLine.getBizStatus()),
//            () -> assertEquals(0, creditApply.getApproveAmount().compareTo(creditLine.getTotalAmount())),
//            () -> assertEquals(1, countWhere("credit_contract", "apply_id = " + creditApply.getApplyId())),
//            () -> assertEquals(1, countWhere("credit_line", "credit_contract_id = " + creditContract.getContractId()))
//        );
//
//        LoanApplyBo loanBo = new LoanApplyBo();
//        loanBo.setCreditContractId(creditContract.getContractId());
//        loanBo.setLineId(creditLine.getLineId());
//        loanBo.setCustomerId(creditApply.getCustomerId());
//        loanBo.setProductId(creditApply.getProductId());
//        loanBo.setLoanAmount(new BigDecimal("3000"));
//        loanBo.setCurrency("MXN");
//        loanBo.setLoanTerm(12);
//        loanBo.setRepayMethod("EQUAL_INSTALLMENT");
//        loanBo.setInterestRate(new BigDecimal("0.120000"));
//        loanBo.setApplyChannel("APP");
//        loanApplyService.insertApply(loanBo);
//        LoanApply loanApply = loanApplyMapper.selectOne(Wrappers.<LoanApply>lambdaQuery()
//            .eq(LoanApply::getCreditContractId, creditContract.getContractId()));
//        LoanApplyBo approval = new LoanApplyBo();
//        approval.setLoanApplyId(loanApply.getLoanApplyId());
//        approval.setApprover("acceptance");
//        loanApplyService.approve(approval);
//        LoanApply approvedLoan = loanApplyMapper.selectById(loanApply.getLoanApplyId());
//        Long loanApplyId = approvedLoan.getLoanApplyId();
//        RiskDecision loanDecision = riskDecisionMapper.selectById(approvedLoan.getRiskDecisionId());
//        assertAll(
//            () -> assertEquals("TO_DISBURSE", approvedLoan.getBizStatus()),
//            () -> assertEquals("PASS", approvedLoan.getRiskResult()),
//            () -> assertNotEquals(creditDecision.getDecisionId(), loanDecision.getDecisionId()),
//            () -> assertEquals("LOAN", loanDecision.getSceneCode()),
//            () -> assertEquals(approvedLoan.getApplyNo(), loanDecision.getRequestId())
//        );
//        assertDecisionEvidence(approvedLoan.getApplyNo(), loanDecision);
//
//        loanApplyService.disburse(loanApplyId);
//        LoanContract loanContract = loanContractMapper.selectOne(Wrappers.<LoanContract>lambdaQuery()
//            .eq(LoanContract::getLoanApplyId, loanApplyId));
//        assertAll(
//            () -> assertEquals("DISBURSED", loanApplyMapper.selectById(loanApplyId).getBizStatus()),
//            () -> assertEquals("REPAYING", loanContract.getBizStatus()),
//            () -> assertEquals(12, countWhere("repay_schedule", "loan_contract_id = " + loanContract.getLoanContractId())),
//            () -> assertEquals(1, countWhere("credit_outbox_event", "event_type = 'LOAN_DISBURSED'")),
//            () -> assertEquals(0, creditLineMapper.selectById(creditLine.getLineId()).getUsedAmount()
//                .compareTo(new BigDecimal("3000.0000000000")))
//        );
//
//        RepayApplyBo repayBo = new RepayApplyBo();
//        repayBo.setLoanContractId(loanContract.getLoanContractId());
//        repayBo.setCreditContractId(creditContract.getContractId());
//        repayBo.setCustomerId(creditApply.getCustomerId());
//        repayBo.setRepayAmount(new BigDecimal("100"));
//        repayBo.setCurrency("MXN");
//        repayBo.setPayChannel("SPEI");
//        repayApplyService.insertApply(repayBo);
//        RepayApply repayApply = repayApplyMapper.selectOne(Wrappers.<RepayApply>lambdaQuery()
//            .eq(RepayApply::getLoanContractId, loanContract.getLoanContractId()));
//        repayApplyService.deduct(repayApply.getRepayApplyId());
//        repayApplyService.verify(repayApply.getRepayApplyId());
//        assertEquals("VERIFIED", repayApplyMapper.selectById(repayApply.getRepayApplyId()).getBizStatus());
//
//        RepaySchedule firstSchedule = repayScheduleMapper.selectOne(Wrappers.<RepaySchedule>lambdaQuery()
//            .eq(RepaySchedule::getLoanContractId, loanContract.getLoanContractId())
//            .eq(RepaySchedule::getPeriod, 1));
//        firstSchedule.setDueDate(LocalDateTime.now().minusDays(10));
//        repayScheduleMapper.updateById(firstSchedule);
//        repayScheduleService.overdue(firstSchedule.getScheduleId(), new BigDecimal("0.24"), new BigDecimal("10"));
//        assertEquals("OVERDUE", repayScheduleMapper.selectById(firstSchedule.getScheduleId()).getBizStatus());
//
//        // 将本轮已提交贷后事件推进到调度可取时点，避免数据库与 JVM 时钟边界使 OVERDUE 留在 PENDING。
//        jdbcTemplate.update("UPDATE credit_outbox_event SET next_retry_time = ? "
//            + "WHERE event_type <> 'RISK_DECISION_REQUEST' AND publish_status = 'PENDING'",
//            LocalDateTime.now().minusSeconds(1));
//        int delivered = eventDeliveryService.compensate(100);
//        String deliveryDebug = jdbcTemplate.queryForList("SELECT event_type, publish_status, last_error "
//            + "FROM credit_outbox_event WHERE event_type <> 'RISK_DECISION_REQUEST' ORDER BY outbox_id").toString();
//        assertEquals(3, delivered, deliveryDebug);
//        RiskAlert alert = alertMapper.selectOne(Wrappers.<RiskAlert>lambdaQuery()
//            .eq(RiskAlert::getLoanContractId, loanContract.getLoanContractId()));
//        List<RiskAction> actions = riskActionService.listByAlert(alert.getAlertId());
//        RiskBehaviorView behavior = behaviorViewMapper.selectOne(Wrappers.<RiskBehaviorView>lambdaQuery()
//            .eq(RiskBehaviorView::getLoanContractId, loanContract.getLoanContractId())
//            .orderByDesc(RiskBehaviorView::getAsOfTime).last("limit 1"));
//        String overdueEventId = value("SELECT event_id FROM credit_outbox_event WHERE event_type = 'OVERDUE'");
//        String behaviorDebug = jdbcTemplate.queryForList("SELECT event_record_id, event_type, loan_contract_id, "
//            + "occurred_time, late_flag, del_flag FROM risk_event ORDER BY occurred_time").toString()
//            + jdbcTemplate.queryForList("SELECT loan_contract_id, as_of_time, event_count, "
//            + "overdue_count, current_overdue_flag FROM risk_behavior_view ORDER BY as_of_time").toString();
//        assertAll(
//            () -> assertEquals(3, count("risk_event")),
//            () -> assertEquals("Y", behavior.getCurrentOverdueFlag(), behaviorDebug),
//            () -> assertEquals(1, behavior.getOverdueCount(), behaviorDebug),
//            () -> assertEquals(overdueEventId, alert.getSourceEventId()),
//            () -> assertTrue(alert.getEvidenceData().contains(overdueEventId)),
//            () -> assertEquals(1, actions.size()),
//            () -> assertEquals("COLLECTION", actions.getFirst().getActionType()),
//            () -> assertTrue(actions.stream().allMatch(action -> overdueEventId.equals(action.getSourceEventId())
//                && alert.getAlertId().equals(action.getAlertId())))
//        );
//
//        // 同一 Outbox 原报文重复投递，risk 返回 DUPLICATE 且不重复累计事件、预警或动作。
//        jdbcTemplate.update("UPDATE credit_outbox_event SET publish_status = 'RETRY', next_retry_time = ? "
//            + "WHERE event_type = 'OVERDUE'", LocalDateTime.now().minusSeconds(1));
//        assertEquals(1, eventDeliveryService.compensate(100));
//        assertAll(
//            () -> assertEquals(3, count("risk_event")),
//            () -> assertEquals(1, count("risk_alert")),
//            () -> assertEquals(1, count("risk_action")),
//            () -> assertEquals("DUPLICATE", jsonMapper.readValue(value(
//                "SELECT result_payload FROM credit_outbox_event WHERE event_type = 'OVERDUE'"),
//                RemoteRiskEventReceipt.class).getStatus())
//        );
//
//        RiskAction collection = actions.getFirst();
//        remoteCreditService.returnProcessingOnce();
//        RiskAction executing = riskActionService.dispatch(collection.getActionId());
//        assertEquals("EXECUTING", executing.getActionStatus());
//        jdbcTemplate.update("UPDATE risk_action SET timeout_time = ? WHERE action_id = ?",
//            LocalDateTime.now().minusSeconds(1), collection.getActionId());
//        assertEquals(1, riskActionService.reconcileTimedOut(10));
//        RiskAction recovered = riskActionMapper.selectById(collection.getActionId());
//        assertAll(
//            () -> assertEquals("SUCCESS", recovered.getActionStatus()),
//            () -> assertEquals("MATCHED", recovered.getReconcileStatus()),
//            () -> assertEquals(1, remoteCreditService.executeCalls()),
//            () -> assertEquals(1, count("credit_risk_action")),
//            () -> assertEquals(1, countWhere("collection_record", "risk_action_request_id = '"
//                + collection.getActionRequestId() + "'"))
//        );
//
//        // 终态重复 dispatch 不新增催收记录；催收 Outbox 回流仍关联原预警和动作。
//        riskActionService.dispatch(collection.getActionId());
//        jdbcTemplate.update("UPDATE credit_outbox_event SET next_retry_time = ? WHERE event_type = 'COLLECTION_RESULT'",
//            LocalDateTime.now().minusSeconds(1));
//        String outboxDebug = jdbcTemplate.queryForList("SELECT event_id, event_type, publish_status, retry_count, last_error "
//            + "FROM credit_outbox_event ORDER BY outbox_id").toString();
//        assertEquals(1, eventDeliveryService.compensate(100), outboxDebug);
//        assertAll(
//            () -> assertEquals(4, count("risk_event")),
//            () -> assertEquals(1, countWhere("collection_record", "risk_action_request_id = '"
//                + collection.getActionRequestId() + "'")),
//            () -> assertEquals(alert.getAlertId(), Long.valueOf(value(
//                "SELECT risk_alert_id FROM collection_record WHERE risk_action_request_id = '"
//                    + collection.getActionRequestId() + "'"))),
//            () -> assertEquals(1, remoteCreditService.executeCalls())
//        );
//    }
//
//    @Test
//    @DisplayName("10.2 进件提交后风险故障不回滚受理，Outbox 原请求补偿及重复处理幂等")
//    void shouldRecoverPostCommitIntakeFailureAndDuplicateDecisionOutbox() {
//        seedProduct();
//        remoteRiskService.failNextEvaluation();
//
//        RemoteApplyResult accepted = intakeService.applyCredit(intakeMessage("SEQ-POST-COMMIT-FAIL"));
//        CreditApply failed = creditApplyMapper.selectById(accepted.getApplyId());
//        assertAll(
//            () -> assertEquals("ACCEPTED", accepted.getStatus()),
//            () -> assertEquals("APPLYING", failed.getBizStatus()),
//            () -> assertEquals("FAIL", failed.getProcessStatus()),
//            () -> assertEquals(1, count("credit_apply")),
//            () -> assertEquals(1, count("credit_customer")),
//            () -> assertEquals(1, count("credit_apply_payload")),
//            () -> assertEquals(0, count("risk_decision")),
//            () -> assertEquals("RETRY", value("SELECT publish_status FROM credit_outbox_event"))
//        );
//
//        jdbcTemplate.update("UPDATE credit_outbox_event SET next_retry_time = ?", LocalDateTime.now().minusSeconds(1));
//        assertEquals(1, creditDecisionService.compensate(10));
//        CreditApply recovered = creditApplyMapper.selectById(accepted.getApplyId());
//        assertAll(
//            () -> assertEquals("EFFECTIVE", recovered.getBizStatus()),
//            () -> assertEquals("PASS", recovered.getRiskResult()),
//            () -> assertEquals(1, count("risk_decision")),
//            () -> assertEquals(1, count("credit_contract")),
//            () -> assertEquals(1, count("credit_line")),
//            () -> assertEquals(2, remoteRiskService.evaluationCalls()),
//            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM credit_outbox_event"))
//        );
//
//        // 强制已保存结果的同一 Outbox 再处理两次，不重新决策、不重复合同或额度。
//        jdbcTemplate.update("UPDATE credit_outbox_event SET publish_status = 'RETRY', next_retry_time = ?",
//            LocalDateTime.now().minusSeconds(1));
//        Long outboxId = jdbcTemplate.queryForObject("SELECT outbox_id FROM credit_outbox_event", Long.class);
//        creditDecisionService.process(outboxId);
//        creditDecisionService.process(outboxId);
//        assertAll(
//            () -> assertEquals(2, remoteRiskService.evaluationCalls()),
//            () -> assertEquals(1, count("risk_decision")),
//            () -> assertEquals(1, count("credit_contract")),
//            () -> assertEquals(1, count("credit_line")),
//            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM credit_outbox_event"))
//        );
//    }
//
//    @Test
//    @DisplayName("10.2 risk 最终成功但 credit 回写失败时 getDecision 对账复用 decisionId 且副作用唯一")
//    void shouldRecoverCreditWritebackFailureThroughDecisionReconcile() {
//        seedProduct();
//        creditApplyService.failNextRiskWriteback();
//
//        RemoteApplyResult accepted = intakeService.applyCredit(intakeMessage("SEQ-WRITEBACK-FAIL"));
//        CreditApply failed = creditApplyMapper.selectById(accepted.getApplyId());
//        Long decisionId = jdbcTemplate.queryForObject("SELECT decision_id FROM risk_decision", Long.class);
//        assertAll(
//            () -> assertEquals("FAIL", failed.getProcessStatus()),
//            () -> assertEquals("APPLYING", failed.getBizStatus()),
//            () -> assertEquals(decisionId, failed.getRiskDecisionId()),
//            () -> assertEquals("PASS", riskDecisionMapper.selectById(decisionId).getRiskResult()),
//            () -> assertEquals(1, remoteRiskService.evaluationCalls()),
//            () -> assertEquals(0, count("credit_contract")),
//            () -> assertEquals("RETRY", value("SELECT publish_status FROM credit_outbox_event"))
//        );
//
//        assertEquals(1, creditDecisionService.reconcile(20));
//        CreditApply recovered = creditApplyMapper.selectById(accepted.getApplyId());
//        Long outboxId = jdbcTemplate.queryForObject("SELECT outbox_id FROM credit_outbox_event", Long.class);
//        creditDecisionService.process(outboxId);
//        assertAll(
//            () -> assertEquals("EFFECTIVE", recovered.getBizStatus()),
//            () -> assertEquals(decisionId, recovered.getRiskDecisionId()),
//            () -> assertEquals(1, remoteRiskService.evaluationCalls()),
//            () -> assertEquals(1, count("risk_decision")),
//            () -> assertEquals(1, count("credit_contract")),
//            () -> assertEquals(1, count("credit_line")),
//            () -> assertEquals(1, countWhere("approve_log", "action = 'APPROVE' AND risk_decision_id = " + decisionId)),
//            () -> assertEquals("SUCCESS", value("SELECT publish_status FROM credit_outbox_event"))
//        );
//    }
//
//    @Test
//    @DisplayName("10.4 H2 归档保留完整证据，篡改或缺证据不会默认通过，敏感详情与匿名接口受控")
//    void shouldProtectArchivedEvidenceAndSensitiveAccess() {
//        RemoteRiskDecisionBo request = DecisionTestFixture.request("REQ-ARCHIVE-H2");
//        request.getContextSnapshot().put("offlineDataVersion", "H2-OFFLINE-V1");
//        RemoteRiskDecisionVo decision = decisionApplicationService.evaluate(request);
//        RiskDecisionDetailVo online = evidenceQueryService.getOnlineDetail(decision.getDecisionId());
//        jdbcTemplate.update("UPDATE risk_decision SET decision_time = ? WHERE decision_id = ?",
//            LocalDateTime.now().minusDays(45), decision.getDecisionId());
//
//        assertEquals(1, archiveService.archiveExpired(LocalDateTime.now()));
//        RiskDecisionDetailVo archived = evidenceQueryService.getArchivedDetail(decision.getDecisionId());
//        assertAll(
//            () -> assertTrue(archived.isArchived()),
//            () -> assertEquals(online.getDecision().getDecisionId(), archived.getDecision().getDecisionId()),
//            () -> assertEquals(online.getPayloads().size(), archived.getPayloads().size()),
//            () -> assertEquals(online.getNodes().size(), archived.getNodes().size()),
//            () -> assertEquals(online.getFeatures().size(), archived.getFeatures().size()),
//            () -> assertEquals(online.getRuleHits().size(), archived.getRuleHits().size()),
//            () -> assertEquals(1, archived.getModels().size()),
//            () -> assertFalse(archived.getFeatures().isEmpty()),
//            () -> assertFalse(archived.getRuleHits().isEmpty()),
//            () -> assertThrows(ServiceException.class,
//                () -> evidenceQueryService.getOnlineDetail(decision.getDecisionId())),
//            () -> assertFalse(value("SELECT archive_payload FROM risk_decision_archive").contains("REQ-ARCHIVE-H2"))
//        );
//
//        jdbcTemplate.update("UPDATE risk_decision_archive SET archive_payload = archive_payload || 'tampered'");
//        assertThrows(RuntimeException.class, () -> evidenceQueryService.getArchivedDetail(decision.getDecisionId()));
//
//        RemoteRiskDecisionBo manualRequest = DecisionTestFixture.request("REQ-SENSITIVE-H2");
//        manualRequest.getContextSnapshot().put("offlineDataVersion", "H2-OFFLINE-V1");
//        manualRequest.getContextSnapshot().put("baseScore", new BigDecimal("600"));
//        RemoteRiskDecisionVo manual = decisionApplicationService.evaluate(manualRequest);
//        RiskReviewTask task = reviewTaskMapper.selectOne(Wrappers.<RiskReviewTask>lambdaQuery()
//            .eq(RiskReviewTask::getDecisionId, manual.getDecisionId()));
//        jdbcTemplate.update("UPDATE risk_decision_feature SET sensitive_level = 'SENSITIVE' WHERE decision_id = ?",
//            manual.getDecisionId());
//        var masked = reviewTaskService.getDetail(task.getReviewTaskId(), 9001L, false);
//        var authorized = reviewTaskService.getDetail(task.getReviewTaskId(), 9002L, true);
//        assertAll(
//            () -> assertTrue(masked.isSensitiveMasked()),
//            () -> assertFalse(authorized.isSensitiveMasked()),
//            () -> assertTrue(masked.getEvidence().getFeatures().stream().allMatch(feature ->
//                "******".equals(feature.getValueString()) && feature.getValueNumber() == null)),
//            () -> assertTrue(authorized.getEvidence().getFeatures().stream().anyMatch(feature ->
//                feature.getValueNumber() != null))
//        );
//
//        RiskDecisionController controller = new RiskDecisionController(riskDecisionService, evidenceQueryService,
//            mock(DecisionReplayService.class));
//        MockMvc mockMvc = MockMvcBuilders.standaloneSetup(controller).addInterceptors(new SaInterceptor()).build();
//        assertAnonymousRejected(() -> mockMvc.perform(get("/decision/archive/{id}", decision.getDecisionId())));
//        assertAnonymousRejected(() -> mockMvc.perform(post("/decision/{id}/replay", decision.getDecisionId())));
//    }
//
//    private void assertDecisionEvidence(String requestId, RiskDecision decision) {
//        RiskDecisionDetailVo detail = evidenceQueryService.getOnlineDetail(decision.getDecisionId());
//        assertAll(
//            () -> assertEquals("SUCCESS", decision.getProcessStatus()),
//            () -> assertEquals("PASS", decision.getRiskResult()),
//            () -> assertEquals("Y", decision.getFinalFlag()),
//            () -> assertEquals(requestId, decision.getRequestId()),
//            () -> assertFalse(detail.getPayloads().isEmpty()),
//            () -> assertFalse(detail.getNodes().isEmpty()),
//            () -> assertFalse(detail.getFeatures().isEmpty()),
//            () -> assertFalse(detail.getRuleHits().isEmpty()),
//            () -> assertTrue(detail.getNodes().stream().anyMatch(node -> "FRAUD_MODEL".equals(node.getNodeId()))),
//            () -> assertEquals(1, detail.getModels().size()),
//            () -> assertEquals("SUCCESS", detail.getModels().getFirst().getModelStatus()),
//            () -> assertTrue(countWhere("biz_status_log", "risk_decision_id = " + decision.getDecisionId()) >= 1),
//            () -> assertNotNull(detail.getVersions()),
//            () -> assertEquals(1, countWhere("risk_outbox_event", "request_id = '" + requestId
//                + "' AND event_type = 'DECISION_FINAL'"))
//        );
//        if ("CREDIT".equals(decision.getSceneCode())) {
//            assertEquals(decision.getDecisionId(), Long.valueOf(value(
//                "SELECT decision_id FROM credit_outbox_event WHERE request_id = '" + requestId + "'")));
//        } else {
//            assertEquals(decision.getDecisionId(), Long.valueOf(value(
//                "SELECT risk_decision_id FROM loan_apply WHERE apply_no = '" + requestId + "'")));
//        }
//    }
//
//    private void seedProduct() {
//        CreditProduct product = new CreditProduct();
//        product.setProductId(1L);
//        product.setProductCode("OFFLINE-ACCEPTANCE");
//        product.setProductName("Offline acceptance");
//        product.setCurrency("MXN");
//        product.setMinAmount(new BigDecimal("1000"));
//        product.setMaxAmount(new BigDecimal("20000"));
//        product.setMinTerm(1);
//        product.setMaxTerm(24);
//        product.setInterestRate(new BigDecimal("0.120000"));
//        product.setCatRate(new BigDecimal("0.200000"));
//        product.setTaxRate(BigDecimal.ZERO);
//        product.setFeeRate(BigDecimal.ZERO);
//        product.setOverdueRate(new BigDecimal("0.240000"));
//        product.setLateFee(new BigDecimal("10"));
//        product.setEffectiveDate(LocalDateTime.now().minusDays(1));
//        product.setExpireDate(LocalDateTime.now().plusYears(1));
//        product.setBizStatus("ON_SHELF");
//        product.setRiskAutoGrant("Y");
//        productMapper.insert(product);
//    }
//
//    private RemoteApplyMessage intakeMessage(String seqNo) {
//        RemoteApplyMessage message = new RemoteApplyMessage();
//        ApplyHeader header = new ApplyHeader();
//        header.setSeqNo(seqNo);
//        header.setPartnerReqNo("PARTNER-" + seqNo);
//        header.setChannel("APP");
//        message.setHeader(header);
//        ApplyInfo apply = new ApplyInfo();
//        apply.setProductId(1L);
//        apply.setApplyAmount(new BigDecimal("12000"));
//        apply.setApplyTerm(12);
//        apply.setCurrency("MXN");
//        apply.setPurpose("OFFLINE_ACCEPTANCE");
//        message.setApplyInfo(apply);
//        CustomerBasicInfo customer = new CustomerBasicInfo();
//        customer.setDocumentType("INE");
//        customer.setDocumentNumber("INE-" + seqNo);
//        customer.setCustomerName("Offline Applicant");
//        message.setCustomerInfo(customer);
//        BuroInfo buro = new BuroInfo();
//        buro.setBuroScore(800);
//        buro.setReportNo("BURO-" + seqNo);
//        message.setBuro(buro);
//        return message;
//    }
//
//    private long count(String table) {
//        Long value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE del_flag = '0'", Long.class);
//        return value == null ? 0 : value;
//    }
//
//    private long countWhere(String table, String condition) {
//        Long value = jdbcTemplate.queryForObject("SELECT COUNT(*) FROM " + table + " WHERE del_flag = '0' AND "
//            + condition, Long.class);
//        return value == null ? 0 : value;
//    }
//
//    private String value(String sql) {
//        return jdbcTemplate.queryForObject(sql, String.class);
//    }
//
//    private void assertAnonymousRejected(ThrowingRequest request) {
//        Exception exception = assertThrows(Exception.class, request::perform);
//        Throwable current = exception;
//        while (current != null && !(current instanceof NotLoginException)) {
//            current = current.getCause();
//        }
//        assertTrue(current instanceof NotLoginException);
//    }
//
//    @FunctionalInterface
//    private interface ThrowingRequest {
//        void perform() throws Exception;
//    }
//}
