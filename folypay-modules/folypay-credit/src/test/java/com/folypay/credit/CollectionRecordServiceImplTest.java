package com.folypay.credit;

import cn.hutool.extra.spring.SpringUtil;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.bo.CollectionRecordBo;
import com.folypay.credit.liteflow.CreditFlowChainExecutor;
import com.folypay.credit.liteflow.CreditFlowContext;
import com.folypay.credit.mapper.CollectionRecordMapper;
import com.folypay.credit.service.IBizStatusLogService;
import com.folypay.credit.service.ICreditOutboxEventService;
import com.folypay.credit.service.impl.CollectionRecordServiceImpl;
import io.github.linpeilie.Converter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.support.StaticApplicationContext;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** 贷后催收记录实际链路与审计回归。 */
@ExtendWith(MockitoExtension.class)
class CollectionRecordServiceImplTest {

    @Mock
    private CollectionRecordMapper collectionRecordMapper;
    @Mock
    private ICreditOutboxEventService outboxEventService;
    @Mock
    private CreditFlowChainExecutor flowChainExecutor;
    @Mock
    private IBizStatusLogService bizStatusLogService;
    @InjectMocks
    private CollectionRecordServiceImpl service;

    @BeforeAll
    static void initializeConverter() {
        StaticApplicationContext context = new StaticApplicationContext();
        context.getBeanFactory().registerSingleton("converter", new Converter());
        context.refresh();
        new SpringUtil().setApplicationContext(context);
    }

    @Test
    void insertRecordExecutesPostloanCollectionChain() {
        CollectionRecordBo bo = new CollectionRecordBo();
        bo.setLoanContractId(2L);
        bo.setCustomerId(11L);
        bo.setCollectionType("SMS");
        bo.setCollector("collector-1");
        bo.setCollectionResult("PROMISED");
        when(collectionRecordMapper.insert(any(CollectionRecord.class))).thenAnswer(invocation -> {
            invocation.getArgument(0, CollectionRecord.class).setRecordId(88L);
            return 1;
        });

        Long recordId = service.insertRecord(bo);

        assertEquals(88L, recordId);
        verify(flowChainExecutor).execute(eq(CreditFlowChainExecutor.POSTLOAN_COLLECTION_CHAIN),
            any(CreditFlowContext.class));
        verify(bizStatusLogService).recordTransition(eq("POSTLOAN"), eq(88L), eq("88"),
            isNull(), isNull(), isNull(), eq("PROMISED"), eq("COLLECTION_RECORD"),
            eq("collector-1"), isNull(), isNull());
    }
}
