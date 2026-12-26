package com.folypay.credit.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.CreditCollectionCase;
import com.folypay.credit.domain.CreditCollectionContactTask;
import com.folypay.credit.domain.CreditCollectionPromise;
import com.folypay.credit.domain.RepayRecord;
import com.folypay.credit.domain.bo.CollectionPerformanceQueryBo;
import com.folypay.credit.domain.vo.CollectionPerformanceDetailVo;
import com.folypay.credit.domain.vo.CollectionPerformanceVo;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.mapper.CreditCollectionCaseMapper;
import com.folypay.credit.mapper.CreditCollectionContactTaskMapper;
import com.folypay.credit.mapper.CreditCollectionPromiseMapper;
import com.folypay.credit.mapper.RepayRecordMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CreditCollectionPerformanceServiceTest {

    @Mock
    private CreditCollectionCaseMapper caseMapper;
    @Mock
    private CollectionRecordMapper recordMapper;
    @Mock
    private CreditCollectionPromiseMapper promiseMapper;
    @Mock
    private RepayRecordMapper repayRecordMapper;
    @Mock
    private CreditCollectionContactTaskMapper contactTaskMapper;

    private CreditCollectionPerformanceService service;
    private final LocalDateTime base = LocalDateTime.of(2026, 12, 10, 9, 0);

    @BeforeEach
    void setUp() {
        service = new CreditCollectionPerformanceService(caseMapper, recordMapper, promiseMapper,
            repayRecordMapper, contactTaskMapper);
    }

    @Test
    void aggregatesCollectorAndAgencyMetricsForComparison() {
        CreditCollectionCase c1 = caseOf(1L, 101L, 1001L, "c1", "INTERNAL", "IN_PROGRESS", 15,
            new BigDecimal("1000"), base);
        CreditCollectionCase c2 = caseOf(2L, 102L, 1002L, "c2", "INTERNAL", "CLOSED", 20,
            new BigDecimal("2000"), base);
        c2.setClosedTime(base.plusHours(2));
        CreditCollectionCase c3 = caseOf(3L, 103L, 1003L, "agencyA", "OUTSOURCED", "IN_PROGRESS", 40,
            new BigDecimal("500"), base);

        when(caseMapper.selectList(any())).thenReturn(List.of(c1, c2, c3));
        when(recordMapper.selectList(any())).thenReturn(List.of(
            recordOf(101L, "PROMISE_PAY"), recordOf(102L, "COMPLAINT"), recordOf(103L, "LOST_CONTACT")));
        when(promiseMapper.selectList(any())).thenReturn(List.of(
            promiseOf(1L, 1L, "KEPT"), promiseOf(2L, 1L, "BROKEN"),
            promiseOf(3L, 2L, "KEPT"), promiseOf(4L, 3L, "ACTIVE")));
        when(repayRecordMapper.selectList(any())).thenReturn(List.of(
            repayOf(101L, "500"), repayOf(102L, "500"), repayOf(103L, "100")));

        CollectionPerformanceQueryBo query = query("COLLECTOR");
        List<CollectionPerformanceVo> collectorRows = service.queryPerformance(query);
        assertEquals(2, collectorRows.size());
        CollectionPerformanceVo c1Vo = collectorRows.get(0);
        assertEquals("c1", c1Vo.getGroupKey());
        assertEquals(1, c1Vo.getCaseCount());
        assertEquals(1, c1Vo.getContactedCaseCount());
        assertEquals(new BigDecimal("1.0000"), c1Vo.getContactRate());
        assertEquals(new BigDecimal("1.0000"), c1Vo.getPromiseRate());
        assertEquals(new BigDecimal("0.5000"), c1Vo.getKeptRate());
        assertEquals(new BigDecimal("0.5000"), c1Vo.getMigrationRate());
        assertEquals(new BigDecimal("0.5000"), c1Vo.getRecoveryRate());
        assertEquals(new BigDecimal("500.00"), c1Vo.getRecoveredAmount());

        CollectionPerformanceVo c2Vo = collectorRows.get(1);
        assertEquals("c2", c2Vo.getGroupKey());
        assertEquals(1, c2Vo.getClosedCaseCount());
        assertEquals(new BigDecimal("1.0000"), c2Vo.getComplaintRate());
        assertEquals(new BigDecimal("1.0000"), c2Vo.getKeptRate());
        assertEquals(new BigDecimal("0.2500"), c2Vo.getRecoveryRate());
        assertEquals(new BigDecimal("2.00"), c2Vo.getAverageHandleHours());

        List<CollectionPerformanceVo> agencyRows = service.queryPerformance(query("AGENCY"));
        assertEquals(1, agencyRows.size());
        CollectionPerformanceVo agency = agencyRows.get(0);
        assertEquals("agencyA", agency.getGroupKey());
        assertEquals("OUTSOURCED", agency.getOwnerType());
        assertEquals(new BigDecimal("1.0000"), agency.getPromiseRate());
        assertEquals(new BigDecimal("0.0000"), agency.getKeptRate());
        assertEquals(new BigDecimal("0.2000"), agency.getRecoveryRate());
        assertEquals(new BigDecimal("0.0000"), agency.getComplaintRate());
    }

    @Test
    void masksDrillDownDetailsByPermissionAndRejectsCrossOwnerAccess() {
        CreditCollectionCase c1 = caseOf(1L, 101L, 1001L, "c1", "INTERNAL", "IN_PROGRESS", 15,
            new BigDecimal("1000"), base);
        CreditCollectionCase c2 = caseOf(2L, 102L, 1002L, "c2", "INTERNAL", "IN_PROGRESS", 20,
            new BigDecimal("2000"), base);
        CreditCollectionCase c3 = caseOf(3L, 103L, 1003L, "agencyA", "OUTSOURCED", "IN_PROGRESS", 40,
            new BigDecimal("500"), base);
        when(caseMapper.selectList(any())).thenReturn(List.of(c1, c2, c3));
        when(recordMapper.selectList(any())).thenReturn(List.of(
            recordOf(101L, "PROMISE_PAY"), recordOf(102L, "COMPLAINT"), recordOf(103L, "NON_SELF")));
        when(promiseMapper.selectList(any())).thenReturn(List.of(promiseOf(1L, 1L, "KEPT")));
        when(repayRecordMapper.selectList(any())).thenReturn(List.of(repayOf(101L, "300")));
        CreditCollectionContactTask task = new CreditCollectionContactTask();
        task.setCaseId(1L);
        task.setRecipientMasked("138***1234");
        when(contactTaskMapper.selectList(any())).thenReturn(List.of(task));

        ServiceException denied = assertThrows(ServiceException.class,
            () -> service.drillDown(query("COLLECTOR"), "c1", "c2", false, false));
        assertTrue(denied.getMessage().contains("无权"));

        List<CollectionPerformanceDetailVo> own = service.drillDown(query("COLLECTOR"), "c1", "c1", false, false);
        assertEquals(1, own.size());
        CollectionPerformanceDetailVo ownDetail = own.get(0);
        assertTrue(ownDetail.isSensitiveMasked());
        assertEquals("C***1001", ownDetail.getCustomerRef());
        assertEquals("L***101", ownDetail.getLoanContractRef());
        assertEquals("138***1234", ownDetail.getContactMasked());
        assertEquals("PROMISE_PAY", ownDetail.getLastCollectionResult());
        assertEquals(1, ownDetail.getKeptPromiseCount());
        assertFalse(ownDetail.getCustomerRef().contains("1001") && !ownDetail.getCustomerRef().startsWith("C***"));

        ServiceException agencyDenied = assertThrows(ServiceException.class,
            () -> service.drillDown(query("AGENCY"), "agencyB", "agencyA", false, false));
        assertTrue(agencyDenied.getMessage().contains("无权"));
        List<CollectionPerformanceDetailVo> agencyOwn = service.drillDown(query("AGENCY"), "agencyA",
            "agencyA", false, true);
        assertEquals(1, agencyOwn.size());
        assertEquals("C***1003", agencyOwn.get(0).getCustomerRef());
        assertTrue(agencyOwn.get(0).isSensitiveMasked());

        List<CollectionPerformanceDetailVo> manager = service.drillDown(query("COLLECTOR"), null,
            "manager", true, true);
        assertEquals(2, manager.size());
        CollectionPerformanceDetailVo raw = manager.stream().filter(d -> d.getCaseId().equals(1L)).findFirst().orElseThrow();
        assertFalse(raw.isSensitiveMasked());
        assertEquals("1001", raw.getCustomerRef());
        assertEquals("101", raw.getLoanContractRef());

        List<CollectionPerformanceDetailVo> managerMasked = service.drillDown(query("COLLECTOR"), null,
            "manager", true, false);
        assertEquals("C***1001", managerMasked.stream().filter(d -> d.getCaseId().equals(1L))
            .findFirst().orElseThrow().getCustomerRef());
    }

    private CollectionPerformanceQueryBo query(String dimension) {
        CollectionPerformanceQueryBo bo = new CollectionPerformanceQueryBo();
        bo.setDimension(dimension);
        bo.setFromTime(base.minusDays(5));
        bo.setToTime(base.plusDays(5));
        return bo;
    }

    private CreditCollectionCase caseOf(Long caseId, Long loanId, Long customerId, String ownerId,
                                        String ownerType, String status, int overdueDays,
                                        BigDecimal overdueAmount, LocalDateTime assignedTime) {
        CreditCollectionCase c = new CreditCollectionCase();
        c.setCaseId(caseId);
        c.setLoanContractId(loanId);
        c.setCustomerId(customerId);
        c.setOwnerId(ownerId);
        c.setOwnerType(ownerType);
        c.setCaseStatus(status);
        c.setOverdueDays(overdueDays);
        c.setOverdueAmount(overdueAmount);
        c.setAssignedTime(assignedTime);
        c.setQueueCode(ownerType);
        return c;
    }

    private CollectionRecord recordOf(Long loanId, String result) {
        CollectionRecord record = new CollectionRecord();
        record.setLoanContractId(loanId);
        record.setStructuredResult(result);
        record.setCollectionResult(result);
        record.setCreateTime(base);
        return record;
    }

    private CreditCollectionPromise promiseOf(Long promiseId, Long caseId, String status) {
        CreditCollectionPromise promise = new CreditCollectionPromise();
        promise.setPromiseId(promiseId);
        promise.setCaseId(caseId);
        promise.setPromiseStatus(status);
        promise.setCreateTime(base);
        return promise;
    }

    private RepayRecord repayOf(Long loanId, String amount) {
        RepayRecord repay = new RepayRecord();
        repay.setLoanContractId(loanId);
        repay.setAmount(new BigDecimal(amount));
        repay.setBizStatus("SUCCESS");
        repay.setRepayTime(base);
        return repay;
    }
}
