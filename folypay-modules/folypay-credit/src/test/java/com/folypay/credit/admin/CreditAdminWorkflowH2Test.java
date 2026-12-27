package com.folypay.credit.admin;

import com.baomidou.mybatisplus.core.MybatisConfiguration;
import com.baomidou.mybatisplus.core.config.GlobalConfig;
import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.credit.admin.config.CreditAdminProperties;
import com.folypay.credit.admin.domain.bo.CreditAdminCommandBo;
import com.folypay.credit.admin.domain.bo.CreditGrantCommandBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionClaimBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.bo.CreditCollectionFollowupBo;
import com.folypay.credit.admin.domain.bo.CreditLineCommandBo;
import com.folypay.credit.admin.domain.bo.CreditReviewDecisionBo;
import com.folypay.credit.admin.domain.vo.CreditAdminReviewVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionCaseVo;
import com.folypay.credit.admin.domain.vo.CreditCollectionQueueItemVo;
import com.folypay.credit.admin.domain.vo.CreditCommandReceiptVo;
import com.folypay.credit.admin.mapper.CreditAdminCommandMapper;
import com.folypay.credit.admin.mapper.CreditAdminReviewMapper;
import com.folypay.credit.admin.service.CreditAdminAccessLogService;
import com.folypay.credit.admin.service.CreditAdminCommandExecutor;
import com.folypay.credit.admin.service.CreditAdminReviewService;
import com.folypay.credit.admin.service.CreditLineAdminService;
import com.folypay.credit.admin.service.CreditGrantAdminService;
import com.folypay.credit.admin.service.CreditLoanAdminService;
import com.folypay.credit.admin.service.CreditRepayAdminService;
import com.folypay.credit.admin.service.CreditRemoteSummaryService;
import com.folypay.credit.admin.service.CreditCollectionAdminService;
import com.folypay.credit.admin.mapper.CreditAdminCollectionCaseMapper;
import com.folypay.credit.admin.mapper.CreditCollectionAdminMapper;
import com.folypay.credit.core.RiskResult;
import com.folypay.credit.core.RiskService;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.bo.CreditApplyBo;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.domain.vo.CreditLineVo;
import com.folypay.credit.domain.vo.CreditApplyVo;
import com.folypay.credit.domain.vo.LoanContractVo;
import com.folypay.credit.domain.vo.LoanApplyVo;
import com.folypay.credit.domain.vo.RepayApplyVo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditContractMapper;
import com.folypay.credit.mapper.CreditLineLogMapper;
import com.folypay.credit.mapper.CreditLineMapper;
import com.folypay.credit.mapper.LoanContractMapper;
import com.folypay.credit.mapper.CreditApplyMapper;
import com.folypay.credit.mapper.CreditPaymentOrderMapper;
import com.folypay.credit.mapper.LoanApplyMapper;
import com.folypay.credit.mapper.RepayApplyMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import com.folypay.credit.mapper.RepayScheduleMapper;
import com.folypay.credit.service.ICollectionRecordService;
import com.folypay.credit.service.ICreditApplyService;
import com.folypay.credit.service.ICreditLineService;
import com.folypay.credit.service.ILoanApplyService;
import com.folypay.credit.service.IRepayApplyService;
import org.apache.ibatis.session.SqlSessionFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.test.context.ContextConfiguration;
import org.springframework.test.context.junit.jupiter.SpringExtension;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.EnableTransactionManagement;
import org.mybatis.spring.annotation.MapperScan;
import tools.jackson.databind.json.JsonMapper;

import javax.sql.DataSource;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 真实 H2 事务验证：命令幂等、双人复核分离、催收并发领取、跟进幂等和版本/权限边界。
 */
@ExtendWith(SpringExtension.class)
@ContextConfiguration(classes = CreditAdminWorkflowH2Test.H2Config.class)
class CreditAdminWorkflowH2Test {

    @Autowired
    private DataSource dataSource;
    @Autowired
    private PlatformTransactionManager transactionManager;
    @Autowired
    private CreditAdminCommandMapper commandMapper;
    @Autowired
    private CreditAdminReviewMapper reviewMapper;
    @Autowired
    private CreditAdminCollectionCaseMapper caseMapper;
    @Autowired
    private CreditCollectionAdminMapper collectionQueueMapper;

    private final JsonMapper jsonMapper = new JsonMapper();
    private CreditAdminCommandExecutor commandExecutor;

    @BeforeEach
    void resetSchema() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("drop table if exists credit_admin_access_log");
        jdbc.execute("drop table if exists credit_admin_collection_case");
        jdbc.execute("drop table if exists credit_admin_review");
        jdbc.execute("drop table if exists credit_admin_command");
        jdbc.execute("drop table if exists collection_record");
        jdbc.execute("drop table if exists repay_schedule");
        jdbc.execute("drop table if exists loan_contract");
        jdbc.execute("""
            create table credit_admin_command (
              command_id bigint primary key, request_id varchar(128) not null unique,
              command_type varchar(64) not null, business_id bigint, actor_id varchar(128) not null,
              request_hash varchar(64) not null, status varchar(24) not null, result_json clob,
              error_message varchar(512), create_time timestamp, update_time timestamp)""");
        jdbc.execute("""
            create table credit_admin_review (
              review_id bigint primary key, request_id varchar(128) not null unique,
              command_type varchar(64) not null, business_id bigint not null, payload_json clob not null,
              expected_version varchar(128), reason varchar(500) not null, requested_by varchar(128) not null,
              requested_time timestamp not null, status varchar(24) not null, reviewed_by varchar(128),
              reviewed_time timestamp, review_note varchar(500), result_json clob, result_message varchar(512))""");
        jdbc.execute("""
            create table credit_admin_collection_case (
              case_id bigint primary key, loan_contract_id bigint not null unique, status varchar(24) not null,
              owner_id varchar(128), owner_name varchar(128), assigned_time timestamp, next_follow_time timestamp,
              version int not null default 0, create_time timestamp, update_time timestamp)""");
        jdbc.execute("""
            create table credit_admin_access_log (
              access_id bigint primary key, actor_id varchar(128) not null, action_type varchar(64) not null,
              resource_type varchar(64) not null, resource_id varchar(128) not null, allowed_flag char(1) not null,
              reason varchar(500), request_id varchar(128), create_time timestamp)""");
        commandExecutor = new CreditAdminCommandExecutor(commandMapper, jsonMapper, transactionManager);
    }

    @Test
    void commandReceiptIsIdempotentAndFailureDoesNotLeaveReceipt() {
        AtomicInteger executions = new AtomicInteger();
        Map<String, Object> payload = Map.of("amount", 100);
        CreditCommandReceiptVo first = commandExecutor.execute("REQ-1", "TEST_COMMAND", 1L, "alice", payload,
            () -> {
                executions.incrementAndGet();
                return Map.of("value", 42);
            });
        CreditCommandReceiptVo replay = commandExecutor.execute("REQ-1", "TEST_COMMAND", 1L, "alice", payload,
            () -> {
                executions.incrementAndGet();
                return Map.of("value", 99);
            });
        assertFalse(first.isIdempotentReplay());
        assertTrue(replay.isIdempotentReplay());
        assertEquals(1, executions.get());
        assertThrows(ServiceException.class, () -> commandExecutor.execute("REQ-1", "TEST_COMMAND", 1L, "alice",
            Map.of("amount", 101), () -> Map.of("value", 100)));
        assertThrows(RuntimeException.class, () -> commandExecutor.execute("REQ-FAIL", "TEST_COMMAND", 1L, "alice",
            payload, () -> {
                throw new IllegalStateException("boom");
            }));
        assertEquals(0L, commandMapper.lambda()
            .eq(com.folypay.credit.admin.domain.CreditAdminCommand::getRequestId, "REQ-FAIL").count());
        CreditCommandReceiptVo retry = commandExecutor.execute("REQ-FAIL", "TEST_COMMAND", 1L, "alice", payload,
            () -> {
                executions.incrementAndGet();
                return Map.of("value", 7);
            });
        assertEquals("SUCCESS", retry.getStatus());
        assertEquals(2, executions.get());
    }

    @Test
    void reviewRequiresAnotherActorAndExecutesApprovedActionExactlyOnce() {
        CreditAdminProperties properties = new CreditAdminProperties();
        properties.setDualReviewCommands(java.util.Set.of("TEST_REVIEW"));
        CreditAdminReviewService reviewService = new CreditAdminReviewService(
            reviewMapper, commandExecutor, properties, jsonMapper);
        AtomicInteger executions = new AtomicInteger();

        CreditAdminReviewVo pending = reviewService.request("RV-1", "TEST_REVIEW", 55L, "alice",
            Map.of("target", 100), "3", "需要人工调整");
        assertEquals("PENDING", pending.getStatus());
        CreditAdminReviewVo pendingReplay = reviewService.request("RV-1", "TEST_REVIEW", 55L, "alice",
            Map.of("target", 100), "3", "需要人工调整");
        assertEquals(pending.getReviewId(), pendingReplay.getReviewId());
        assertEquals(0, executions.get());

        CreditReviewDecisionBo selfDecision = decision("DEC-SELF", true);
        assertThrows(ServiceException.class, () -> reviewService.decide(pending.getReviewId(), selfDecision.getRequestId(),
            true, null, "alice", "TEST_REVIEW", review -> {
                executions.incrementAndGet();
                return Map.of("done", true);
            }));
        assertEquals(0, executions.get());
        assertEquals("PENDING", reviewService.getRequired(pending.getReviewId()).getStatus());

        CreditReviewDecisionBo approved = decision("DEC-OK", true);
        CreditAdminReviewVo executed = reviewService.decide(pending.getReviewId(), approved.getRequestId(),
            true, "复核通过", "bob", "TEST_REVIEW", review -> {
                executions.incrementAndGet();
                return Map.of("done", true);
            });
        assertEquals("EXECUTED", executed.getStatus());
        assertEquals("bob", executed.getReviewedBy());
        assertEquals(1, executions.get());

        CreditAdminReviewVo replay = reviewService.decide(pending.getReviewId(), approved.getRequestId(),
            true, "复核通过", "bob", "TEST_REVIEW", review -> {
                executions.incrementAndGet();
                return Map.of("done", false);
            });
        assertEquals("EXECUTED", replay.getStatus());
        assertEquals(1, executions.get());
        assertThrows(ServiceException.class, () -> reviewService.decide(pending.getReviewId(), "DEC-ANOTHER",
            true, "再次复核", "bob", "TEST_REVIEW", review -> {
                executions.incrementAndGet();
                return Map.of("done", true);
            }));

        CreditAdminReviewVo rejectedPending = reviewService.request("RV-2", "TEST_REVIEW", 56L, "alice",
            Map.of("target", 200), "1", "另一个调整");
        CreditAdminReviewVo rejected = reviewService.decide(rejectedPending.getReviewId(), "DEC-REJECT",
            false, "风险不接受", "bob", "TEST_REVIEW", review -> {
                executions.incrementAndGet();
                return Map.of("done", true);
            });
        assertEquals("REJECTED", rejected.getStatus());
        assertEquals(1, executions.get());
    }

    @Test
    void lineAdjustmentUsesExistingDomainAndRejectsStaleOrSelfReview() {
        CreditAdminProperties properties = new CreditAdminProperties();
        CreditAdminReviewService reviewService = new CreditAdminReviewService(
            reviewMapper, commandExecutor, properties, jsonMapper);
        CreditLineMapper lineMapper = Mockito.mock(CreditLineMapper.class);
        CreditLineLogMapper lineLogMapper = Mockito.mock(CreditLineLogMapper.class);
        CreditContractMapper contractMapper = Mockito.mock(CreditContractMapper.class);
        ICreditLineService lineService = Mockito.mock(ICreditLineService.class);
        CreditLineVo line = new CreditLineVo();
        line.setLineId(9L);
        line.setVersion(4);
        line.setBizStatus("NORMAL");
        line.setTotalAmount(new BigDecimal("1000"));
        line.setUsedAmount(new BigDecimal("100"));
        line.setAvailableAmount(new BigDecimal("900"));
        line.setFrozenAmount(BigDecimal.ZERO);
        line.setCurrency("MXN");
        when(lineMapper.selectAdminById(9L)).thenReturn(line);
        CreditLineAdminService service = new CreditLineAdminService(lineMapper, lineLogMapper, contractMapper,
            lineService, commandExecutor, reviewService, jsonMapper);

        CreditLineCommandBo command = new CreditLineCommandBo();
        command.setRequestId("LINE-ADJ-1");
        command.setExpectedVersion("4");
        command.setTargetTotal(new BigDecimal("1500"));
        command.setReason("人工提额");
        CreditAdminReviewVo pending = service.requestAdjustment(9L, command, "alice");
        assertEquals("PENDING", pending.getStatus());
        verify(lineService, never()).adjustTotal(any(), any(), anyString(), anyString(), anyString());
        assertEquals(pending.getReviewId(), service.requestAdjustment(9L, command, "alice").getReviewId());

        assertThrows(ServiceException.class, () -> service.decideAdjustment(pending.getReviewId(),
            decision("LINE-SELF", true), "alice"));
        verify(lineService, never()).adjustTotal(any(), any(), anyString(), anyString(), anyString());

        CreditAdminReviewVo executed = service.decideAdjustment(pending.getReviewId(),
            decision("LINE-DEC-1", true), "bob");
        assertEquals("EXECUTED", executed.getStatus());
        verify(lineService).adjustTotal(eq(9L), eq(new BigDecimal("1500")), eq("人工提额"),
            eq("ADMIN_ADJUST"), eq("REVIEW:" + pending.getReviewId()));

        CreditLineCommandBo stale = new CreditLineCommandBo();
        stale.setRequestId("LINE-ADJ-STALE");
        stale.setExpectedVersion("3");
        stale.setTargetTotal(new BigDecimal("1200"));
        stale.setReason("旧版本");
        assertThrows(ServiceException.class, () -> service.requestAdjustment(9L, stale, "alice"));
    }

    @Test
    void grantApproveReplayReturnsFirstReceiptAfterApplyVersionAdvanced() {
        CreditApplyMapper applyMapper = Mockito.mock(CreditApplyMapper.class);
        CreditApplyVo before = applyVo(20L, "APPLYING", LocalDateTime.of(2026, 12, 20, 12, 0));
        CreditApplyVo after = applyVo(20L, "EFFECTIVE", LocalDateTime.of(2026, 12, 20, 12, 1));
        when(applyMapper.selectAdminById(20L)).thenReturn(before, after, after);
        ICreditApplyService applyService = Mockito.mock(ICreditApplyService.class);
        CreditGrantAdminService service = new CreditGrantAdminService(applyMapper,
            Mockito.mock(com.folypay.credit.mapper.CreditContractMapper.class),
            Mockito.mock(CreditLineMapper.class), Mockito.mock(com.folypay.credit.mapper.ApproveLogMapper.class),
            applyService, commandExecutor, Mockito.mock(CreditAdminReviewService.class),
            Mockito.mock(CreditRemoteSummaryService.class), jsonMapper);
        CreditGrantCommandBo command = new CreditGrantCommandBo();
        command.setRequestId("GRANT-REPLAY-1");
        command.setExpectedVersion(before.getUpdateTime().toString());
        command.setOpinion("E2E replay");

        CreditCommandReceiptVo first = service.approve(20L, command, "alice");
        assertFalse(first.isIdempotentReplay());
        assertEquals("EFFECTIVE", ((Map<?, ?>) first.getResult()).get("bizStatus"));
        CreditCommandReceiptVo replay = service.approve(20L, command, "alice");
        assertTrue(replay.isIdempotentReplay());
        assertEquals(first.getRequestId(), replay.getRequestId());
        Map<?, ?> firstResult = (Map<?, ?>) first.getResult();
        Map<?, ?> replayResult = (Map<?, ?>) replay.getResult();
        for (String key : List.of("applyId", "action", "processStatus", "bizStatus", "applyVersion")) {
            assertEquals(String.valueOf(firstResult.get(key)), String.valueOf(replayResult.get(key)), key);
        }
        verify(applyService, times(1)).approve(any(CreditApplyBo.class));
        verify(applyMapper, times(2)).selectAdminById(20L);
    }

    @Test
    void lineFreezeReplayDoesNotRecheckAdvancedVersionOrRepeatDomainWrite() {
        CreditLineMapper lineMapper = Mockito.mock(CreditLineMapper.class);
        CreditLineVo before = lineVo(9L, 4, "NORMAL", "6000");
        CreditLineVo after = lineVo(9L, 5, "FROZEN", "6000");
        when(lineMapper.selectAdminById(9L)).thenReturn(before, after);
        ICreditLineService lineService = Mockito.mock(ICreditLineService.class);
        CreditLineAdminService service = new CreditLineAdminService(lineMapper,
            Mockito.mock(CreditLineLogMapper.class), Mockito.mock(CreditContractMapper.class), lineService,
            commandExecutor, Mockito.mock(CreditAdminReviewService.class), jsonMapper);
        CreditLineCommandBo command = new CreditLineCommandBo();
        command.setRequestId("LINE-FREEZE-REPLAY-1");
        command.setExpectedVersion("4");
        command.setReason("E2E replay");

        CreditCommandReceiptVo first = service.freeze(9L, command, "alice");
        assertFalse(first.isIdempotentReplay());
        assertEquals(5, ((Number) ((Map<?, ?>) first.getResult()).get("version")).intValue());
        CreditCommandReceiptVo replay = service.freeze(9L, command, "alice");
        assertTrue(replay.isIdempotentReplay());
        assertEquals(5, ((Number) ((Map<?, ?>) replay.getResult()).get("version")).intValue());
        assertEquals("FROZEN", ((Map<?, ?>) replay.getResult()).get("bizStatus"));
        verify(lineService, times(1)).freeze(9L, "E2E replay");
        verify(lineMapper, times(2)).selectAdminById(9L);
    }

    @Test
    void loanDisburseReplayReturnsFirstReceiptAndDoesNotCallDomainAgain() {
        LoanApplyMapper applyMapper = Mockito.mock(LoanApplyMapper.class);
        LoanApplyVo before = loanVo(31L, "TO_DISBURSE", LocalDateTime.of(2026, 12, 20, 13, 0));
        LoanApplyVo after = loanVo(31L, "DISBURSED", LocalDateTime.of(2026, 12, 20, 13, 1));
        when(applyMapper.selectAdminById(31L)).thenReturn(before, after);
        ILoanApplyService loanService = Mockito.mock(ILoanApplyService.class);
        CreditLoanAdminService service = new CreditLoanAdminService(applyMapper,
            Mockito.mock(LoanContractMapper.class), Mockito.mock(CreditContractMapper.class),
            Mockito.mock(CreditApplyMapper.class), Mockito.mock(CreditLineMapper.class),
            Mockito.mock(RepayScheduleMapper.class), Mockito.mock(RepayApplyMapper.class),
            Mockito.mock(CreditPaymentOrderMapper.class), loanService, commandExecutor,
            Mockito.mock(CreditRemoteSummaryService.class), Mockito.mock(RiskService.class));
        CreditAdminCommandBo command = new CreditAdminCommandBo();
        command.setRequestId("LOAN-DISBURSE-REPLAY-1");
        command.setExpectedVersion(before.getUpdateTime().toString());
        command.setReason("E2E replay");

        Map<String, Object> first = service.disburse(31L, command, "alice");
        assertEquals("DISBURSED", first.get("bizStatus"));
        assertEquals("LOAN_DISBURSE", first.get("action"));
        Map<String, Object> replay = service.disburse(31L, command, "alice");
        for (String key : List.of("loanApplyId", "action", "processStatus", "bizStatus", "applyVersion",
            "triggeredBy", "requestId")) {
            assertEquals(String.valueOf(first.get(key)), String.valueOf(replay.get(key)), key);
        }
        verify(loanService, times(1)).disburse(31L);
        verify(applyMapper, times(2)).selectAdminById(31L);
    }

    @Test
    void loanRecoverQueriesRiskResultAndReplayIsIdempotent() {
        LoanApplyMapper applyMapper = Mockito.mock(LoanApplyMapper.class);
        LoanApplyVo before = loanVo(32L, "APPLYING", LocalDateTime.of(2026, 12, 27, 8, 30));
        before.setApplyNo("LA-RECOVER-32");
        before.setProcessStatus("FAIL");
        LoanApplyVo after = loanVo(32L, "TO_DISBURSE", LocalDateTime.of(2026, 12, 27, 8, 31));
        after.setApplyNo("LA-RECOVER-32");
        after.setRiskDecisionId(213710367244162050L);
        after.setRiskResult("PASS");
        after.setRiskProcessStatus("SUCCESS");
        after.setRiskFinalFlag("Y");
        when(applyMapper.selectAdminById(32L)).thenReturn(before, after);
        RiskService riskService = Mockito.mock(RiskService.class);
        RiskResult decision = RiskResult.pass(700);
        decision.setDecisionId(213710367244162050L);
        decision.setRequestId("LA-RECOVER-32");
        when(riskService.getDecision("LOAN", "LA-RECOVER-32")).thenReturn(decision);
        ILoanApplyService loanService = Mockito.mock(ILoanApplyService.class);
        CreditLoanAdminService service = new CreditLoanAdminService(applyMapper,
            Mockito.mock(LoanContractMapper.class), Mockito.mock(CreditContractMapper.class),
            Mockito.mock(CreditApplyMapper.class), Mockito.mock(CreditLineMapper.class),
            Mockito.mock(RepayScheduleMapper.class), Mockito.mock(RepayApplyMapper.class),
            Mockito.mock(CreditPaymentOrderMapper.class), loanService, commandExecutor,
            Mockito.mock(CreditRemoteSummaryService.class), riskService);
        CreditAdminCommandBo command = new CreditAdminCommandBo();
        command.setRequestId("LOAN-RECOVER-1");
        command.setExpectedVersion(before.getUpdateTime().toString());
        command.setReason("手工按风险结果恢复");

        CreditCommandReceiptVo first = service.recover(32L, command, "alice");
        CreditCommandReceiptVo replay = service.recover(32L, command, "alice");

        assertEquals("LOAN_RECOVER", ((Map<?, ?>) first.getResult()).get("action"));
        assertEquals("TO_DISBURSE", ((Map<?, ?>) first.getResult()).get("bizStatus"));
        assertEquals(213710367244162050L, ((Number) ((Map<?, ?>) first.getResult()).get("riskDecisionId")).longValue());
        assertFalse(first.isIdempotentReplay());
        assertTrue(replay.isIdempotentReplay());
        verify(riskService, times(1)).getDecision("LOAN", "LA-RECOVER-32");
        verify(loanService, times(1)).applyRiskResult(eq(32L), any(RiskResult.class));
    }

    @Test
    void repayDeductReplayReturnsFirstReceiptAndDoesNotCallDomainAgain() {
        RepayApplyMapper applyMapper = Mockito.mock(RepayApplyMapper.class);
        RepayApplyVo before = repayVo(41L, "PROCESSING", "TO_VERIFY", LocalDateTime.of(2026, 12, 20, 14, 0));
        RepayApplyVo after = repayVo(41L, "PROCESSING", "TO_VERIFY", LocalDateTime.of(2026, 12, 20, 14, 1));
        when(applyMapper.selectAdminById(41L)).thenReturn(before, after);
        IRepayApplyService repayService = Mockito.mock(IRepayApplyService.class);
        CreditRepayAdminService service = new CreditRepayAdminService(applyMapper,
            Mockito.mock(RepayScheduleMapper.class), Mockito.mock(RepayRecordMapper.class),
            Mockito.mock(LoanContractMapper.class), Mockito.mock(CreditPaymentOrderMapper.class),
            repayService, commandExecutor);
        CreditAdminCommandBo command = new CreditAdminCommandBo();
        command.setRequestId("REPAY-DEDUCT-REPLAY-1");
        command.setExpectedVersion(before.getUpdateTime().toString());
        command.setReason("E2E replay");

        Map<String, Object> first = service.deduct(41L, command, "alice");
        assertEquals("REPAY_DEDUCT", first.get("action"));
        Map<String, Object> replay = service.deduct(41L, command, "alice");
        for (String key : List.of("repayApplyId", "action", "processStatus", "bizStatus", "applyVersion",
            "triggeredBy", "requestId")) {
            assertEquals(String.valueOf(first.get(key)), String.valueOf(replay.get(key)), key);
        }
        verify(repayService, times(1)).deduct(41L);
        verify(applyMapper, times(2)).selectAdminById(41L);
    }

    @Test
    void repayCancelReplayReturnsFirstReceiptAndDoesNotCallDomainAgain() {
        RepayApplyMapper applyMapper = Mockito.mock(RepayApplyMapper.class);
        RepayApplyVo before = repayVo(42L, "PENDING", "TO_VERIFY", LocalDateTime.of(2026, 12, 25, 14, 0));
        RepayApplyVo after = repayVo(42L, "CANCELED", "CANCELED", LocalDateTime.of(2026, 12, 25, 14, 1));
        when(applyMapper.selectAdminById(42L)).thenReturn(before, after);
        IRepayApplyService repayService = Mockito.mock(IRepayApplyService.class);
        CreditRepayAdminService service = new CreditRepayAdminService(applyMapper,
            Mockito.mock(RepayScheduleMapper.class), Mockito.mock(RepayRecordMapper.class),
            Mockito.mock(LoanContractMapper.class), Mockito.mock(CreditPaymentOrderMapper.class),
            repayService, commandExecutor);
        CreditAdminCommandBo command = new CreditAdminCommandBo();
        command.setRequestId("REPAY-CANCEL-REPLAY-1");
        command.setExpectedVersion(before.getUpdateTime().toString());
        command.setReason("重复申请作废");

        CreditCommandReceiptVo first = service.cancel(42L, command, "alice");
        assertEquals("REPAY_CANCEL", ((Map<?, ?>) first.getResult()).get("action"));
        assertEquals("CANCELED", ((Map<?, ?>) first.getResult()).get("processStatus"));
        CreditCommandReceiptVo replay = service.cancel(42L, command, "alice");
        assertTrue(replay.isIdempotentReplay());
        assertEquals("REPAY_CANCEL", ((Map<?, ?>) replay.getResult()).get("action"));
        verify(repayService, times(1)).cancel(42L, "alice", "重复申请作废");
        verify(applyMapper, times(2)).selectAdminById(42L);
    }

    private static CreditApplyVo applyVo(Long id, String status, LocalDateTime updateTime) {
        CreditApplyVo vo = new CreditApplyVo();
        vo.setApplyId(id);
        vo.setApplyNo("CA-REPLAY-" + id);
        vo.setProcessStatus("SUCCESS");
        vo.setBizStatus(status);
        vo.setUpdateTime(updateTime);
        return vo;
    }

    private static CreditLineVo lineVo(Long id, int version, String status, String total) {
        CreditLineVo vo = new CreditLineVo();
        vo.setLineId(id);
        vo.setVersion(version);
        vo.setBizStatus(status);
        vo.setTotalAmount(new BigDecimal(total));
        vo.setUsedAmount(BigDecimal.ZERO);
        vo.setAvailableAmount(new BigDecimal(total));
        vo.setFrozenAmount(BigDecimal.ZERO);
        vo.setCurrency("MXN");
        return vo;
    }

    private static LoanApplyVo loanVo(Long id, String status, LocalDateTime updateTime) {
        LoanApplyVo vo = new LoanApplyVo();
        vo.setLoanApplyId(id);
        vo.setApplyNo("LA-REPLAY-" + id);
        vo.setProcessStatus("SUCCESS");
        vo.setBizStatus(status);
        vo.setUpdateTime(updateTime);
        return vo;
    }

    private static RepayApplyVo repayVo(Long id, String processStatus, String bizStatus, LocalDateTime updateTime) {
        RepayApplyVo vo = new RepayApplyVo();
        vo.setRepayApplyId(id);
        vo.setApplyNo("RA-REPLAY-" + id);
        vo.setProcessStatus(processStatus);
        vo.setBizStatus(bizStatus);
        vo.setUpdateTime(updateTime);
        return vo;
    }

    @Test
    void collectionClaimIsConcurrencySafeAndFollowupIsAppendOnlyIdempotent() throws Exception {
        CreditCollectionAdminMapper queueMapper = Mockito.mock(CreditCollectionAdminMapper.class);
        LoanContractMapper loanContractMapper = Mockito.mock(LoanContractMapper.class);
        RepayScheduleMapper scheduleMapper = Mockito.mock(RepayScheduleMapper.class);
        CollectionRecordMapper recordMapper = Mockito.mock(CollectionRecordMapper.class);
        ICollectionRecordService recordService = Mockito.mock(ICollectionRecordService.class);
        CreditAdminAccessLogService accessLogService = Mockito.mock(CreditAdminAccessLogService.class);
        CreditAdminProperties properties = new CreditAdminProperties();
        LoanContractVo contract = new LoanContractVo();
        contract.setLoanContractId(77L);
        contract.setBillNo("BILL-77");
        contract.setCustomerId(123L);
        when(loanContractMapper.selectAdminById(77L)).thenReturn(contract);
        when(scheduleMapper.selectCount(any())).thenReturn(1L);
        when(scheduleMapper.selectList(any())).thenReturn(List.of());
        when(recordService.insertRecord(any())).thenReturn(1234L);
        CreditCollectionAdminService service = new CreditCollectionAdminService(queueMapper, caseMapper,
            loanContractMapper, scheduleMapper, recordMapper, recordService, commandExecutor, accessLogService, properties);

        ExecutorService pool = Executors.newFixedThreadPool(2);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try {
            Future<String> alice = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    service.claim(77L, claim("CLAIM-A"), "alice");
                    return "alice";
                } catch (RuntimeException exception) {
                    return "failed";
                }
            });
            Future<String> bob = pool.submit(() -> {
                ready.countDown();
                start.await(5, TimeUnit.SECONDS);
                try {
                    service.claim(77L, claim("CLAIM-B"), "bob");
                    return "bob";
                } catch (RuntimeException exception) {
                    return "failed";
                }
            });
            assertTrue(ready.await(5, TimeUnit.SECONDS));
            start.countDown();
            String a = alice.get(20, TimeUnit.SECONDS);
            String b = bob.get(20, TimeUnit.SECONDS);
            assertTrue(("alice".equals(a) && "failed".equals(b)) || ("bob".equals(b) && "failed".equals(a)),
                "并发领取只允许一个人成功: " + a + "/" + b);
        } finally {
            pool.shutdownNow();
        }
        List<Map<String, Object>> cases = new JdbcTemplate(dataSource).queryForList(
            "select * from credit_admin_collection_case where loan_contract_id = 77");
        assertEquals(1, cases.size());
        String owner = String.valueOf(cases.getFirst().get("owner_id"));
        assertTrue("alice".equals(owner) || "bob".equals(owner));

        CreditCollectionFollowupBo followup = new CreditCollectionFollowupBo();
        followup.setRequestId("FOLLOW-1");
        followup.setCollectionType("WHATSAPP");
        followup.setCollectionResult("人工已联系");
        followup.setContent("线下人工 WhatsApp 跟进，未调用发送渠道");
        CreditCommandReceiptVo first = service.followup(77L, followup, owner);
        CreditCommandReceiptVo replay = service.followup(77L, followup, owner);
        assertFalse(first.isIdempotentReplay());
        assertTrue(replay.isIdempotentReplay());
        verify(recordService, times(1)).insertRecord(any(CollectionRecordBo.class));
        @SuppressWarnings("unchecked")
        Map<String, Object> result = (Map<String, Object>) first.getResult();
        assertEquals("MANUAL_REGISTERED", result.get("recordSource"));
        assertEquals("MANUAL_REGISTERED", result.get("deliveryStatus"));

        String other = "alice".equals(owner) ? "bob" : "alice";
        CreditCollectionFollowupBo unauthorized = new CreditCollectionFollowupBo();
        unauthorized.setRequestId("FOLLOW-2");
        unauthorized.setCollectionType("CALL");
        unauthorized.setCollectionResult("未接通");
        unauthorized.setContent("未领取该案件的人员不可追加");
        assertThrows(ServiceException.class, () -> service.followup(77L, unauthorized, other));
        verify(recordService, times(1)).insertRecord(any(CollectionRecordBo.class));
    }

    @Test
    void queueAggregatesRealOverdueSchedulesWithDatabasePagination() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table loan_contract(loan_contract_id bigint primary key, bill_no varchar(64),"
            + " customer_id bigint, principal decimal(18,2), currency varchar(8), biz_status varchar(32),"
            + " create_dept bigint, create_by bigint, create_time timestamp)");
        jdbc.execute("create table repay_schedule(schedule_id bigint primary key, loan_contract_id bigint,"
            + " biz_status varchar(32), due_date timestamp, remain_amount decimal(18,2))");
        jdbc.execute("create table collection_record(record_id bigint primary key, loan_contract_id bigint,"
            + " promise_date timestamp, next_follow_time timestamp, create_time timestamp)");
        jdbc.update("insert into loan_contract values(77,'BILL-77',123,1000,'MXN','REPAYING',1,1,now())");
        jdbc.update("insert into repay_schedule values(1,77,'OVERDUE',dateadd('DAY',-10,now()),120)");
        jdbc.update("insert into repay_schedule values(2,77,'OVERDUE',dateadd('DAY',-5,now()),80)");
        jdbc.update("insert into collection_record values(88,77,dateadd('DAY',2,now()),dateadd('DAY',1,now()),now())");
        jdbc.update("insert into credit_admin_collection_case(case_id,loan_contract_id,status,owner_id,owner_name,"
            + "assigned_time,version,create_time,update_time) values(99,77,'ASSIGNED','alice','alice',now(),0,now(),now())");

        CreditCollectionAdminService service = new CreditCollectionAdminService(collectionQueueMapper, caseMapper,
            Mockito.mock(LoanContractMapper.class), Mockito.mock(RepayScheduleMapper.class),
            Mockito.mock(CollectionRecordMapper.class), Mockito.mock(ICollectionRecordService.class),
            commandExecutor, Mockito.mock(CreditAdminAccessLogService.class), new CreditAdminProperties());
        CreditCollectionQueueQueryBo query = new CreditCollectionQueueQueryBo();
        query.setOwnerId("alice");
        query.setSortField("overdueAmount");
        PageQuery pageQuery = new PageQuery();
        pageQuery.setPageNum(1);
        pageQuery.setPageSize(10);
        PageResult<CreditCollectionQueueItemVo> page = service.queue(query, pageQuery);
        assertEquals(1L, page.getTotal());
        CreditCollectionQueueItemVo row = page.getRows().iterator().next();
        assertEquals(77L, row.getLoanContractId());
        assertEquals(2, row.getOverdueScheduleCount());
        assertEquals(0, new BigDecimal("200").compareTo(row.getOverdueAmount()));
        assertEquals("alice", row.getOwnerName());
        assertNotNull(row.getLatestPromiseDate());
        assertTrue(row.getMaxOverdueDays() >= 10);
    }

    @Test
    void queuePageSizeIsClampedToConfiguredMaximumAndOffsetIsStable() {
        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
        jdbc.execute("create table loan_contract(loan_contract_id bigint primary key, bill_no varchar(64),"
            + " customer_id bigint, principal decimal(18,2), currency varchar(8), biz_status varchar(32),"
            + " create_dept bigint, create_by bigint, create_time timestamp)");
        jdbc.execute("create table repay_schedule(schedule_id bigint primary key, loan_contract_id bigint,"
            + " biz_status varchar(32), due_date timestamp, remain_amount decimal(18,2))");
        jdbc.execute("create table collection_record(record_id bigint primary key, loan_contract_id bigint,"
            + " promise_date timestamp, next_follow_time timestamp, create_time timestamp)");
        for (long i = 1; i <= 120; i++) {
            jdbc.update("insert into loan_contract values(?,?,?,?,?,?,?,?,now())", i, "BILL-" + i, i,
                new BigDecimal("100"), "MXN", "REPAYING", 1, 1);
            jdbc.update("insert into repay_schedule values(?,?,?,dateadd('DAY', -1, now()),?)", i, i,
                "OVERDUE", new BigDecimal("100"));
        }
        CreditCollectionAdminService service = new CreditCollectionAdminService(collectionQueueMapper, caseMapper,
            Mockito.mock(LoanContractMapper.class), Mockito.mock(RepayScheduleMapper.class),
            Mockito.mock(CollectionRecordMapper.class), Mockito.mock(ICollectionRecordService.class),
            commandExecutor, Mockito.mock(CreditAdminAccessLogService.class), new CreditAdminProperties());
        CreditCollectionQueueQueryBo query = new CreditCollectionQueueQueryBo();
        PageQuery first = new PageQuery();
        first.setPageNum(1);
        first.setPageSize(500);
        PageResult<CreditCollectionQueueItemVo> page1 = service.queue(query, first);
        assertEquals(120L, page1.getTotal());
        assertEquals(100, page1.getRows().size(), "单页最多100条，防止无界分页");
        PageQuery second = new PageQuery();
        second.setPageNum(2);
        second.setPageSize(100);
        PageResult<CreditCollectionQueueItemVo> page2 = service.queue(query, second);
        assertEquals(20, page2.getRows().size());
        assertEquals(120L, page2.getTotal());
    }

    private static CreditCollectionClaimBo claim(String requestId) {
        CreditCollectionClaimBo bo = new CreditCollectionClaimBo();
        bo.setRequestId(requestId);
        return bo;
    }

    private static CreditReviewDecisionBo decision(String requestId, boolean approved) {
        CreditReviewDecisionBo bo = new CreditReviewDecisionBo();
        bo.setRequestId(requestId);
        bo.setApproved(approved);
        return bo;
    }

    @Configuration(proxyBeanMethods = false)
    @EnableTransactionManagement(proxyTargetClass = true)
    @MapperScan("com.folypay.credit.admin.mapper")
    static class H2Config {
        @Bean
        DataSource dataSource() {
            return new DriverManagerDataSource(
                "jdbc:h2:mem:credit_admin_workflow;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1;LOCK_TIMEOUT=10000",
                "sa", "");
        }

        @Bean
        SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
            MybatisConfiguration configuration = new MybatisConfiguration();
            configuration.setMapUnderscoreToCamelCase(true);
            GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
                .setDbConfig(new GlobalConfig.DbConfig()).setSqlInjector(new DefaultSqlInjector()));
            MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
            factory.setDataSource(dataSource);
            factory.setConfiguration(configuration);
            MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
            interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
            factory.setPlugins(interceptor);
            return factory.getObject();
        }

        @Bean
        PlatformTransactionManager transactionManager(DataSource dataSource) {
            return new DataSourceTransactionManager(dataSource);
        }

        @Bean
        JsonMapper jsonMapper() {
            return new JsonMapper();
        }
    }
}
