//package com.folypay.risk.support;
//
//import com.baomidou.mybatisplus.core.MybatisConfiguration;
//import com.baomidou.mybatisplus.core.config.GlobalConfig;
//import com.baomidou.mybatisplus.core.injector.DefaultSqlInjector;
//import com.baomidou.mybatisplus.core.toolkit.GlobalConfigUtils;
//import com.baomidou.mybatisplus.extension.plugins.MybatisPlusInterceptor;
//import com.baomidou.mybatisplus.extension.plugins.inner.OptimisticLockerInnerInterceptor;
//import com.baomidou.mybatisplus.spring.MybatisSqlSessionFactoryBean;
//import com.folypay.common.core.exception.ServiceException;
//import com.folypay.common.core.utils.SpringUtils;
//import com.folypay.credit.api.RemoteCreditService;
//import com.folypay.credit.api.domain.RemoteCreditActionBo;
//import com.folypay.credit.api.domain.RemoteCreditActionVo;
//import com.folypay.credit.api.domain.RemoteCreditCancelBo;
//import com.folypay.credit.api.domain.RemoteCreditLine;
//import com.folypay.credit.api.domain.RemoteLoanApplyBo;
//import com.folypay.credit.api.domain.RemoteLoanApplyVo;
//import com.folypay.credit.api.domain.RemoteLoanContract;
//import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
//import com.folypay.credit.api.domain.apply.RemoteApplyResult;
//import com.folypay.credit.core.PaymentService;
//import com.folypay.credit.config.properties.CreditPaymentProperties;
//import com.folypay.credit.core.payment.MockPaymentChannelGateway;
//import com.folypay.credit.core.RepayPlanEngine;
//import com.folypay.credit.core.RiskDecisionRequestFactory;
//import com.folypay.credit.core.RiskSuggestionValidator;
//import com.folypay.credit.core.WriteOffEngine;
//import com.folypay.credit.core.impl.DubboRiskServiceImpl;
//import com.folypay.credit.domain.CustomerInfo;
//import com.folypay.credit.dubbo.RemoteCreditServiceImpl;
//import com.folypay.credit.liteflow.CreditFlowChainExecutor;
//import com.folypay.credit.liteflow.FlowNodeLogAspect;
//import com.folypay.credit.mapper.ApproveLogMapper;
//import com.folypay.credit.mapper.BizStatusLogMapper;
//import com.folypay.credit.mapper.CollectionRecordMapper;
//import com.folypay.credit.mapper.CreditApplyMapper;
//import com.folypay.credit.mapper.CreditApplyPayloadMapper;
//import com.folypay.credit.mapper.CreditInstallmentIntakeMapper;
//import com.folypay.credit.mapper.CreditContractMapper;
//import com.folypay.credit.mapper.CreditCustomerAddressMapper;
//import com.folypay.credit.mapper.CreditCustomerBankMapper;
//import com.folypay.credit.mapper.CreditCustomerBuroMapper;
//import com.folypay.credit.mapper.CreditCustomerDeviceMapper;
//import com.folypay.credit.mapper.CreditCustomerDocumentMapper;
//import com.folypay.credit.mapper.CreditCustomerEmploymentMapper;
//import com.folypay.credit.mapper.CreditCustomerMapper;
//import com.folypay.credit.mapper.CreditLineLogMapper;
//import com.folypay.credit.mapper.CreditLineMapper;
//import com.folypay.credit.mapper.CreditOutboxEventMapper;
//import com.folypay.credit.mapper.CreditProductMapper;
//import com.folypay.credit.mapper.CreditPaymentAttemptMapper;
//import com.folypay.credit.mapper.CreditPaymentEventMapper;
//import com.folypay.credit.mapper.CreditPaymentOrderMapper;
//import com.folypay.credit.mapper.CreditRiskActionMapper;
//import com.folypay.credit.mapper.LoanApplyMapper;
//import com.folypay.credit.mapper.LoanContractMapper;
//import com.folypay.credit.mapper.RepayApplyMapper;
//import com.folypay.credit.mapper.RepayRecordMapper;
//import com.folypay.credit.mapper.RepayScheduleMapper;
//import com.folypay.credit.notify.MallNotifyService;
//import com.folypay.credit.service.IBizStatusLogService;
//import com.folypay.credit.service.IPaymentPostingService;
//import com.folypay.credit.service.ICreditIntakeExtraService;
//import com.folypay.credit.service.ICustomerInfoService;
//import com.folypay.credit.service.IIdentityVerificationService;
//import com.folypay.credit.service.IInstallmentJourneyService;
//import com.folypay.credit.service.ILoanContractService;
//import com.folypay.credit.service.impl.ApproveLogServiceImpl;
//import com.folypay.credit.service.impl.BizStatusLogServiceImpl;
//import com.folypay.credit.service.impl.CollectionRecordServiceImpl;
//import com.folypay.credit.service.impl.CreditApplyServiceImpl;
//import com.folypay.credit.service.impl.CreditIntakeServiceImpl;
//import com.folypay.credit.service.impl.CreditLineServiceImpl;
//import com.folypay.credit.service.impl.CreditOutboxEventServiceImpl;
//import com.folypay.credit.service.impl.CreditRiskActionServiceImpl;
//import com.folypay.credit.service.impl.CreditRiskDecisionService;
//import com.folypay.credit.service.impl.CreditRiskEventDeliveryService;
//import com.folypay.credit.service.impl.LoanApplyServiceImpl;
//import com.folypay.credit.service.impl.LoanContractServiceImpl;
//import com.folypay.credit.service.impl.PaymentApplicationServiceImpl;
//import com.folypay.credit.service.impl.PaymentPostingServiceImpl;
//import com.folypay.credit.service.impl.RepayApplyServiceImpl;
//import com.folypay.credit.service.impl.RepaymentPostingService;
//import com.folypay.credit.service.impl.RepayScheduleServiceImpl;
//import com.folypay.risk.api.RemoteRiskService;
//import com.folypay.risk.api.domain.RemoteRiskDecisionBo;
//import com.folypay.risk.api.domain.RemoteRiskDecisionVo;
//import com.folypay.risk.api.domain.RemoteRiskEventBo;
//import com.folypay.risk.api.domain.RemoteRiskEventReceipt;
//import com.folypay.risk.api.domain.RemoteRiskSupplementResultVo;
//import com.folypay.risk.api.domain.RemoteRiskSupplementSubmitBo;
//import com.folypay.risk.config.properties.RiskEvidenceProperties;
//import com.folypay.risk.core.decision.DecisionArbitrator;
//import com.folypay.risk.core.decision.DecisionRequestFingerprint;
//import com.folypay.risk.core.decision.DecisionRequestValidator;
//import com.folypay.risk.core.decision.DecisionResponseMapper;
//import com.folypay.risk.core.decision.DecisionStateMapper;
//import com.folypay.risk.core.decision.DecisionStrategyExecutor;
//import com.folypay.risk.core.decision.DecisionVariablePreparer;
//import com.folypay.risk.core.decision.DecisionVersionResolver;
//import com.folypay.risk.core.decision.ReleasedDecisionStrategyExecutor;
//import com.folypay.risk.core.decision.RiskDecisionEvidencePersistence;
//import com.folypay.risk.core.decision.RiskDecisionOutboxFactory;
//import com.folypay.risk.core.evidence.DecisionArchiveCodec;
//import com.folypay.risk.core.evidence.DecisionArchiveRepository;
//import com.folypay.risk.core.evidence.DatabaseHistoricalArtifactStore;
//import com.folypay.risk.core.evidence.DecisionEvidenceAssembler;
//import com.folypay.risk.core.evidence.DecisionEvidenceRepository;
//import com.folypay.risk.core.evidence.EvidenceObjectStorage;
//import com.folypay.risk.core.evidence.MyBatisDecisionArchiveRepository;
//import com.folypay.risk.core.evidence.MyBatisDecisionEvidenceRepository;
//import com.folypay.risk.core.evidence.TieredEvidencePayloadStorage;
//import com.folypay.risk.core.model.ModelExecutor;
//import com.folypay.risk.core.model.ModelValidationGate;
//import com.folypay.risk.core.model.ScorecardModelExecutor;
//import com.folypay.risk.core.strategy.StrategyAssessmentEvaluator;
//import com.folypay.risk.core.strategy.StrategyCompiler;
//import com.folypay.risk.core.strategy.StrategyDefinitionCodec;
//import com.folypay.risk.core.strategy.StrategyDependencyValidator;
//import com.folypay.risk.core.strategy.StrategyGuardrailEvaluator;
//import com.folypay.risk.core.strategy.StrategyRegressionService;
//import com.folypay.risk.core.strategy.StrategyReleaseSelector;
//import com.folypay.risk.core.variable.ExternalVariableProvider;
//import com.folypay.risk.core.variable.OfflineVariableRepository;
//import com.folypay.risk.dubbo.RemoteRiskServiceImpl;
//import com.folypay.risk.event.PostloanStrategy;
//import com.folypay.risk.event.RiskActionApplicationService;
//import com.folypay.risk.event.RiskBehaviorViewService;
//import com.folypay.risk.event.RiskCollectionEffectService;
//import com.folypay.risk.event.RiskEventApplicationService;
//import com.folypay.risk.event.RiskEventInboundService;
//import com.folypay.risk.event.RiskPostloanService;
//import com.folypay.risk.liteflow.decision.DecisionArbitrateComponent;
//import com.folypay.risk.liteflow.decision.DecisionInitComponent;
//import com.folypay.risk.liteflow.decision.EvidencePersistComponent;
//import com.folypay.risk.liteflow.decision.RequestValidateComponent;
//import com.folypay.risk.liteflow.decision.StrategyExecuteComponent;
//import com.folypay.risk.liteflow.decision.VariablePrepareComponent;
//import com.folypay.risk.liteflow.decision.VersionResolveComponent;
//import com.folypay.risk.mapper.HistoricalArtifactMapper;
//import com.folypay.risk.mapper.RiskActionMapper;
//import com.folypay.risk.mapper.RiskAlertMapper;
//import com.folypay.risk.mapper.RiskBehaviorViewMapper;
//import com.folypay.risk.mapper.RiskCollectionOutcomeMapper;
//import com.folypay.risk.mapper.RiskDecisionArchiveMapper;
//import com.folypay.risk.mapper.RiskDecisionFeatureMapper;
//import com.folypay.risk.mapper.RiskDecisionMapper;
//import com.folypay.risk.mapper.RiskDecisionModelMapper;
//import com.folypay.risk.mapper.RiskDecisionNodeMapper;
//import com.folypay.risk.mapper.RiskDecisionPayloadMapper;
//import com.folypay.risk.mapper.RiskDecisionRuleHitMapper;
//import com.folypay.risk.mapper.RiskEventMapper;
//import com.folypay.risk.mapper.RiskModelMapper;
//import com.folypay.risk.mapper.RiskModelValidationMapper;
//import com.folypay.risk.mapper.RiskModelVersionMapper;
//import com.folypay.risk.mapper.RiskOutboxEventMapper;
//import com.folypay.risk.mapper.RiskPostloanSampleMapper;
//import com.folypay.risk.mapper.RiskReviewActionMapper;
//import com.folypay.risk.mapper.RiskReviewTaskMapper;
//import com.folypay.risk.mapper.RiskStrategyMapper;
//import com.folypay.risk.mapper.RiskStrategyReleaseMapper;
//import com.folypay.risk.mapper.RiskStrategyVersionMapper;
//import com.folypay.risk.mapper.RiskVariableMapper;
//import com.folypay.risk.mapper.RiskVariableSetItemMapper;
//import com.folypay.risk.mapper.RiskVariableSetMapper;
//import com.folypay.risk.mapper.RiskVariableVersionMapper;
//import com.folypay.risk.mapper.RiskYDefMapper;
//import com.folypay.risk.service.DecisionApplicationService;
//import com.folypay.risk.service.RiskSupplementCommandService;
//import com.folypay.risk.service.DecisionArchiveService;
//import com.folypay.risk.service.DecisionEvidenceQueryService;
//import com.folypay.risk.service.DecisionReplayService;
//import com.folypay.risk.service.IRiskDecisionService;
//import com.folypay.risk.service.IRiskListEntryService;
//import com.folypay.risk.service.IRiskModelVersionService;
//import com.folypay.risk.service.IRiskReviewTaskService;
//import com.folypay.risk.service.IRiskStrategyNodeService;
//import com.folypay.risk.service.IRiskStrategyReleaseService;
//import com.folypay.risk.service.ModelInvocationService;
//import com.folypay.risk.service.impl.RiskDecisionServiceImpl;
//import com.folypay.risk.service.impl.RiskEventServiceImpl;
//import com.folypay.risk.service.impl.RiskModelVersionServiceImpl;
//import com.folypay.risk.service.impl.RiskReviewTaskServiceImpl;
//import com.folypay.risk.service.impl.RiskStrategyReleaseServiceImpl;
//import com.folypay.risk.service.impl.RiskStrategyVersionServiceImpl;
//import com.yomahub.liteflow.core.FlowExecutor;
//import com.yomahub.liteflow.springboot.config.LiteflowMainAutoConfiguration;
//import com.yomahub.liteflow.springboot.config.LiteflowPropertyAutoConfiguration;
//import io.github.linpeilie.Converter;
//import org.apache.ibatis.session.SqlSessionFactory;
//import org.mockito.Mockito;
//import org.mybatis.spring.annotation.MapperScan;
//import org.springframework.beans.factory.ObjectProvider;
//import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.ComponentScan;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.context.annotation.FilterType;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.datasource.DataSourceTransactionManager;
//import org.springframework.jdbc.datasource.DriverManagerDataSource;
//import org.springframework.test.context.TestPropertySource;
//import org.springframework.test.util.ReflectionTestUtils;
//import org.springframework.transaction.PlatformTransactionManager;
//import org.springframework.transaction.annotation.EnableTransactionManagement;
//import org.springframework.transaction.annotation.Transactional;
//import tools.jackson.databind.json.JsonMapper;
//
//import javax.sql.DataSource;
//import java.util.List;
//import java.util.Map;
//import java.util.concurrent.ConcurrentHashMap;
//import java.util.concurrent.atomic.AtomicInteger;
//
///** 离线验收共享配置：真实服务、真实 Mapper、H2 与可控进程内远程适配器。 */
//@Configuration(proxyBeanMethods = false)
//@ComponentScan(basePackages = "com.folypay.credit.liteflow", excludeFilters = {
//    @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = {CreditFlowChainExecutor.class, FlowNodeLogAspect.class})
//})
//@ImportAutoConfiguration({LiteflowMainAutoConfiguration.class, LiteflowPropertyAutoConfiguration.class})
//@TestPropertySource(properties = {
//    "liteflow.enable=true",
//    "liteflow.rule-source=classpath:liteflow/credit-chain.el.xml",
//    "liteflow.print-banner=false",
//    "liteflow.print-execution-log=false"
//})
//@EnableTransactionManagement(proxyTargetClass = true)
//@MapperScan({"com.folypay.risk.mapper", "com.folypay.credit.mapper"})
//public class OfflineCreditRiskTestConfig {
//
//    @Bean
//    DataSource dataSource() {
//        return new DriverManagerDataSource(
//            "jdbc:h2:mem:offline_acceptance;MODE=MySQL;DATABASE_TO_LOWER=TRUE;DB_CLOSE_DELAY=-1", "sa", "");
//    }
//
//    @Bean
//    SqlSessionFactory sqlSessionFactory(DataSource dataSource) throws Exception {
//        MybatisConfiguration configuration = new MybatisConfiguration();
//        configuration.setMapUnderscoreToCamelCase(true);
//        GlobalConfigUtils.setGlobalConfig(configuration, new GlobalConfig()
//            .setDbConfig(new GlobalConfig.DbConfig())
//            .setSqlInjector(new DefaultSqlInjector()));
//        MybatisSqlSessionFactoryBean factory = new MybatisSqlSessionFactoryBean();
//        factory.setDataSource(dataSource);
//        factory.setConfiguration(configuration);
//        MybatisPlusInterceptor interceptor = new MybatisPlusInterceptor();
//        interceptor.addInnerInterceptor(new OptimisticLockerInnerInterceptor());
//        factory.setPlugins(interceptor);
//        return factory.getObject();
//    }
//
//    @Bean
//    PlatformTransactionManager transactionManager(DataSource dataSource) {
//        return new DataSourceTransactionManager(dataSource);
//    }
//
//    @Bean
//    JdbcTemplate jdbcTemplate(DataSource dataSource) {
//        return new JdbcTemplate(dataSource);
//    }
//
//    @Bean
//    JsonMapper jsonMapper() {
//        return JsonMapper.builder().build();
//    }
//
//    @Bean
//    Converter converter() {
//        return new Converter();
//    }
//
//    @Bean
//    SpringUtils springUtils() {
//        return new SpringUtils();
//    }
//
//    @Bean
//    CreditFlowChainExecutor creditFlowChainExecutor(FlowExecutor flowExecutor) {
//        return new CreditFlowChainExecutor(flowExecutor);
//    }
//
//    @Bean
//    RepayPlanEngine repayPlanEngine() {
//        return new RepayPlanEngine();
//    }
//
//    @Bean
//    WriteOffEngine writeOffEngine() {
//        return new WriteOffEngine();
//    }
//
//    @Bean
//    PaymentService paymentService() {
//        PaymentService service = Mockito.mock(PaymentService.class);
//        Mockito.when(service.disburse(Mockito.any(), Mockito.any(), Mockito.anyString()))
//            .thenAnswer(invocation -> "H2-DISBURSE-" + invocation.getArgument(2));
//        Mockito.when(service.deduct(Mockito.any(), Mockito.any(), Mockito.anyString()))
//            .thenAnswer(invocation -> "H2-DEDUCT-" + invocation.getArgument(2));
//        return service;
//    }
//
//    @Bean
//    CreditPaymentProperties creditPaymentProperties() {
//        CreditPaymentProperties properties = new CreditPaymentProperties();
//        properties.setEnabled(true);
//        properties.setProvider("mock");
//        properties.setPayloadKey("0123456789abcdef0123456789abcdef");
//        properties.getMock().setEnabled(true);
//        properties.getMock().setResult("SUCCESS");
//        CreditPaymentProperties.Channel route = new CreditPaymentProperties.Channel();
//        route.setCode("SPEI");
//        route.setProvider("mock");
//        route.setMerchantId("OFFLINE-RISK-MERCHANT");
//        route.setCountry("MX");
//        route.setEnabled(true);
//        route.setPaymentTypes(java.util.List.of("DISBURSEMENT", "REPAYMENT", "DOWN_PAYMENT"));
//        properties.getChannels().add(route);
//        return properties;
//    }
//
//    @Bean
//    MockPaymentChannelGateway mockPaymentChannelGateway(CreditPaymentProperties properties) {
//        return new MockPaymentChannelGateway(properties);
//    }
//
//    @Bean
//    RepaymentPostingService repaymentPostingService(RepayApplyMapper applyMapper,
//                                                    RepayScheduleMapper scheduleMapper,
//                                                    RepayRecordMapper recordMapper,
//                                                    LoanContractMapper loanContractMapper,
//                                                    CreditFlowChainExecutor flowChainExecutor,
//                                                    IBizStatusLogService bizStatusLogService,
//                                                    CreditOutboxEventServiceImpl outboxEventService) {
//        return new RepaymentPostingService(applyMapper, scheduleMapper, recordMapper, loanContractMapper,
//            flowChainExecutor, bizStatusLogService, outboxEventService);
//    }
//
//    @Bean
//    IPaymentPostingService paymentPostingService(CreditPaymentOrderMapper orderMapper,
//                                                 LoanApplyMapper loanApplyMapper,
//                                                 LoanContractMapper loanContractMapper,
//                                                 RepayScheduleMapper scheduleMapper,
//                                                 CreditProductMapper productMapper,
//                                                 CreditLineMapper lineMapper,
//                                                 CreditContractMapper creditContractMapper,
//                                                 RepayApplyMapper repayApplyMapper,
//                                                 CreditFlowChainExecutor flowChainExecutor,
//                                                 CreditOutboxEventServiceImpl outboxEventService,
//                                                 MallNotifyService mallNotifyService,
//                                                 IBizStatusLogService bizStatusLogService,
//                                                 ApproveLogServiceImpl approveLogService,
//                                                 RepaymentPostingService repaymentPostingService,
//                                                 CreditPaymentProperties properties) {
//        return new PaymentPostingServiceImpl(orderMapper, loanApplyMapper, loanContractMapper, scheduleMapper,
//            productMapper, lineMapper, creditContractMapper, repayApplyMapper, flowChainExecutor, outboxEventService,
//            mallNotifyService, bizStatusLogService, approveLogService, repaymentPostingService, properties);
//    }
//
//    @Bean
//    PaymentApplicationServiceImpl paymentApplicationService(CreditPaymentOrderMapper orderMapper,
//                                                           CreditPaymentAttemptMapper attemptMapper,
//                                                           CreditPaymentEventMapper eventMapper,
//                                                           CreditCustomerBankMapper bankMapper,
//                                                           CreditPaymentProperties properties,
//                                                           MockPaymentChannelGateway gateway,
//                                                           IPaymentPostingService postingService,
//                                                           ApproveLogServiceImpl approveLogService,
//                                                           MallNotifyService mallNotifyService,
//                                                           PlatformTransactionManager transactionManager) {
//        return new PaymentApplicationServiceImpl(orderMapper, attemptMapper, eventMapper, bankMapper, properties,
//            java.util.List.of(gateway), postingService, approveLogService, mallNotifyService, transactionManager);
//    }
//
//    @Bean
//    BizStatusLogServiceImpl bizStatusLogService(BizStatusLogMapper bizStatusLogMapper) {
//        return new BizStatusLogServiceImpl(bizStatusLogMapper);
//    }
//
//    @Bean
//    RiskEvidenceProperties riskEvidenceProperties() {
//        RiskEvidenceProperties properties = new RiskEvidenceProperties();
//        properties.setLargePayloadThresholdBytes(1024);
//        properties.setEncryptionKey("0123456789abcdef");
//        properties.setOnlineDays(30);
//        properties.setRetentionDays(3650);
//        properties.setArchiveBatchSize(20);
//        return properties;
//    }
//
//    @Bean
//    EvidenceObjectStorage evidenceObjectStorage() {
//        Map<String, byte[]> objects = new ConcurrentHashMap<>();
//        return new EvidenceObjectStorage() {
//            @Override
//            public String put(String objectKey, byte[] content) {
//                String uri = "memory://" + objectKey;
//                objects.put(uri, content.clone());
//                return uri;
//            }
//
//            @Override
//            public byte[] get(String uri) {
//                byte[] content = objects.get(uri);
//                if (content == null) {
//                    throw new ServiceException("内存证据对象不存在");
//                }
//                return content.clone();
//            }
//        };
//    }
//
//    @Bean
//    TieredEvidencePayloadStorage evidencePayloadStorage(EvidenceObjectStorage objectStorage,
//                                                          RiskEvidenceProperties properties) {
//        return new TieredEvidencePayloadStorage(objectStorage, properties);
//    }
//
//    @Bean
//    DecisionResponseMapper decisionResponseMapper(JsonMapper jsonMapper) {
//        return new DecisionResponseMapper(jsonMapper);
//    }
//
//    @Bean
//    RiskDecisionOutboxFactory riskDecisionOutboxFactory(JsonMapper jsonMapper,
//                                                         DecisionResponseMapper responseMapper) {
//        return new RiskDecisionOutboxFactory(jsonMapper, responseMapper);
//    }
//
//    @Bean
//    RiskDecisionServiceImpl riskDecisionService(RiskDecisionMapper decisionMapper) {
//        return new RiskDecisionServiceImpl(decisionMapper);
//    }
//
//    @Bean
//    DecisionEvidenceRepository decisionEvidenceRepository(RiskDecisionMapper decisionMapper,
//                                                           RiskDecisionPayloadMapper payloadMapper,
//                                                           RiskDecisionNodeMapper nodeMapper,
//                                                           RiskDecisionFeatureMapper featureMapper,
//                                                           RiskDecisionRuleHitMapper ruleHitMapper,
//                                                           RiskDecisionModelMapper modelMapper,
//                                                           RiskReviewActionMapper reviewActionMapper) {
//        return new MyBatisDecisionEvidenceRepository(decisionMapper, payloadMapper, nodeMapper,
//            featureMapper, ruleHitMapper, modelMapper, reviewActionMapper);
//    }
//
//    @Bean
//    DecisionArchiveCodec decisionArchiveCodec(JsonMapper jsonMapper, RiskEvidenceProperties properties) {
//        return new DecisionArchiveCodec(jsonMapper, properties);
//    }
//
//    @Bean
//    DecisionArchiveRepository decisionArchiveRepository(RiskDecisionArchiveMapper archiveMapper,
//                                                         DecisionArchiveCodec archiveCodec) {
//        return new MyBatisDecisionArchiveRepository(archiveMapper, archiveCodec);
//    }
//
//    @Bean
//    DecisionEvidenceQueryService decisionEvidenceQueryService(DecisionEvidenceRepository evidenceRepository,
//                                                               DecisionArchiveRepository archiveRepository) {
//        return new DecisionEvidenceQueryService(evidenceRepository, archiveRepository, new DecisionEvidenceAssembler());
//    }
//
//    @Bean
//    DecisionArchiveService decisionArchiveService(DecisionEvidenceRepository evidenceRepository,
//                                                   DecisionArchiveRepository archiveRepository,
//                                                   DecisionArchiveCodec archiveCodec,
//                                                   RiskEvidenceProperties properties) {
//        return new DecisionArchiveService(evidenceRepository, archiveRepository, archiveCodec, properties);
//    }
//
//    @Bean
//    IRiskReviewTaskService riskReviewTaskService(RiskReviewTaskMapper reviewTaskMapper,
//                                                  RiskReviewActionMapper reviewActionMapper,
//                                                  RiskDecisionRuleHitMapper ruleHitMapper,
//                                                  DecisionEvidenceQueryService evidenceQueryService) {
//        return new RiskReviewTaskServiceImpl(reviewTaskMapper, reviewActionMapper, ruleHitMapper, evidenceQueryService);
//    }
//
//    @Bean
//    RiskDecisionEvidencePersistence riskDecisionEvidencePersistence(
//        RiskDecisionNodeMapper nodeMapper, RiskDecisionPayloadMapper payloadMapper,
//        RiskDecisionFeatureMapper featureMapper, RiskDecisionRuleHitMapper ruleHitMapper,
//        RiskDecisionModelMapper modelMapper, RiskOutboxEventMapper outboxMapper,
//        RiskDecisionOutboxFactory outboxFactory, IRiskReviewTaskService reviewTaskService,
//        JsonMapper jsonMapper, TieredEvidencePayloadStorage payloadStorage) {
//        return new RiskDecisionEvidencePersistence(nodeMapper, payloadMapper, featureMapper,
//            ruleHitMapper, modelMapper, outboxMapper, outboxFactory, reviewTaskService, jsonMapper, payloadStorage);
//    }
//
//    @Bean
//    EvidencePersistComponent evidencePersistComponent(RiskDecisionEvidencePersistence evidencePersistence,
//                                                       IRiskDecisionService decisionService) {
//        return new EvidencePersistComponent(evidencePersistence, decisionService);
//    }
//
//    @Bean
//    StrategyDefinitionCodec strategyDefinitionCodec(JsonMapper jsonMapper) {
//        return new StrategyDefinitionCodec(jsonMapper);
//    }
//
//    @Bean
//    StrategyDependencyValidator strategyDependencyValidator(RiskVariableMapper variableMapper,
//                                                             RiskVariableVersionMapper variableVersionMapper,
//                                                             RiskVariableSetMapper variableSetMapper,
//                                                             RiskVariableSetItemMapper variableSetItemMapper) {
//        return new StrategyDependencyValidator(variableMapper, variableVersionMapper, variableSetMapper, variableSetItemMapper);
//    }
//
//    @Bean
//    RiskStrategyVersionServiceImpl riskStrategyVersionService(RiskStrategyVersionMapper versionMapper,
//                                                               RiskStrategyMapper strategyMapper,
//                                                               StrategyDefinitionCodec definitionCodec,
//                                                               StrategyDependencyValidator dependencyValidator) {
//        return new RiskStrategyVersionServiceImpl(versionMapper, strategyMapper, Mockito.mock(IRiskStrategyNodeService.class),
//            new StrategyCompiler(), definitionCodec, dependencyValidator, new StrategyRegressionService());
//    }
//
//    @Bean
//    RiskStrategyReleaseServiceImpl riskStrategyReleaseService(RiskStrategyReleaseMapper releaseMapper,
//                                                               RiskStrategyMapper strategyMapper,
//                                                               RiskStrategyVersionMapper versionMapper,
//                                                               RiskStrategyVersionServiceImpl versionService,
//                                                               JsonMapper jsonMapper) {
//        return new RiskStrategyReleaseServiceImpl(releaseMapper, strategyMapper, versionMapper, versionService,
//            new StrategyReleaseSelector(), new StrategyGuardrailEvaluator(jsonMapper));
//    }
//
//    @Bean
//    ModelValidationGate modelValidationGate(JsonMapper jsonMapper) {
//        return new ModelValidationGate(jsonMapper);
//    }
//
//    @Bean
//    RiskModelVersionServiceImpl riskModelVersionService(RiskModelVersionMapper modelVersionMapper,
//                                                         RiskModelMapper modelMapper,
//                                                         RiskYDefMapper yDefMapper,
//                                                         RiskModelValidationMapper validationMapper,
//                                                         ModelValidationGate validationGate) {
//        return new RiskModelVersionServiceImpl(modelVersionMapper, modelMapper, yDefMapper, validationMapper, validationGate);
//    }
//
//    @Bean
//    ScorecardModelExecutor scorecardModelExecutor(JsonMapper jsonMapper) {
//        return new ScorecardModelExecutor(jsonMapper);
//    }
//
//    @Bean
//    ModelInvocationService modelInvocationService(IRiskModelVersionService modelVersionService,
//                                                   RiskDecisionModelMapper decisionModelMapper,
//                                                   TieredEvidencePayloadStorage payloadStorage,
//                                                   JsonMapper jsonMapper,
//                                                   List<ModelExecutor> modelExecutors) {
//        return new ModelInvocationService(modelVersionService, decisionModelMapper, payloadStorage, jsonMapper, modelExecutors);
//    }
//
//    @Bean
//    IRiskListEntryService riskListEntryService() {
//        return Mockito.mock(IRiskListEntryService.class);
//    }
//
//    @Bean
//    StrategyAssessmentEvaluator strategyAssessmentEvaluator(StrategyDefinitionCodec definitionCodec,
//                                                             JsonMapper jsonMapper) {
//        return new StrategyAssessmentEvaluator(definitionCodec, jsonMapper);
//    }
//
//    @Bean
//    ReleasedDecisionStrategyExecutor releasedDecisionStrategyExecutor(IRiskStrategyReleaseService releaseService,
//                                                                       IRiskListEntryService listEntryService,
//                                                                       ModelInvocationService modelInvocationService,
//                                                                       StrategyAssessmentEvaluator assessmentEvaluator,
//                                                                       JsonMapper jsonMapper) {
//        return new ReleasedDecisionStrategyExecutor(releaseService, listEntryService, modelInvocationService,
//            assessmentEvaluator, jsonMapper);
//    }
//
//    @Bean
//    DecisionVersionResolver decisionVersionResolver(RiskStrategyMapper strategyMapper,
//                                                     RiskStrategyVersionMapper versionMapper,
//                                                     IRiskStrategyReleaseService releaseService) {
//        return new DecisionVersionResolver(strategyMapper, versionMapper, releaseService);
//    }
//
//    @Bean
//    DecisionVariablePreparer decisionVariablePreparer(RiskVariableSetMapper variableSetMapper,
//                                                       RiskVariableSetItemMapper variableSetItemMapper,
//                                                       RiskVariableVersionMapper variableVersionMapper,
//                                                       IRiskModelVersionService modelVersionService,
//                                                       JsonMapper jsonMapper,
//                                                       List<ModelExecutor> modelExecutors,
//                                                       ObjectProvider<ExternalVariableProvider> externalProvider,
//                                                       ObjectProvider<OfflineVariableRepository> offlineRepository) {
//        return new DecisionVariablePreparer(variableSetMapper, variableSetItemMapper, variableVersionMapper,
//            modelVersionService, jsonMapper, modelExecutors, externalProvider, offlineRepository);
//    }
//
//    @Bean
//    DatabaseHistoricalArtifactStore historicalArtifactStore(RiskStrategyVersionMapper versionMapper,
//                                                             HistoricalArtifactMapper artifactMapper) {
//        return new DatabaseHistoricalArtifactStore(versionMapper, artifactMapper);
//    }
//
//    @Bean
//    DecisionReplayService decisionReplayService(DecisionEvidenceQueryService evidenceQueryService,
//                                                 DatabaseHistoricalArtifactStore artifactStore,
//                                                 TieredEvidencePayloadStorage payloadStorage,
//                                                 StrategyDefinitionCodec definitionCodec,
//                                                 JsonMapper jsonMapper,
//                                                 List<ModelExecutor> modelExecutors) {
//        return new DecisionReplayService(evidenceQueryService, artifactStore, payloadStorage, definitionCodec,
//            jsonMapper, modelExecutors);
//    }
//
//    @Bean
//    OfflineDecisionAssetFixture offlineDecisionAssetFixture(RiskStrategyMapper strategyMapper,
//                                                             RiskStrategyVersionMapper versionMapper,
//                                                             RiskStrategyReleaseMapper releaseMapper,
//                                                             RiskVariableMapper variableMapper,
//                                                             RiskVariableVersionMapper variableVersionMapper,
//                                                             RiskVariableSetMapper variableSetMapper,
//                                                             RiskVariableSetItemMapper variableSetItemMapper,
//                                                             RiskModelMapper modelMapper,
//                                                             RiskModelVersionMapper modelVersionMapper,
//                                                             RiskModelValidationMapper validationMapper,
//                                                             JsonMapper jsonMapper) {
//        return new OfflineDecisionAssetFixture(strategyMapper, versionMapper, releaseMapper, variableMapper,
//            variableVersionMapper, variableSetMapper, variableSetItemMapper, modelMapper, modelVersionMapper,
//            validationMapper, jsonMapper);
//    }
//
//    @Bean
//    DecisionApplicationService decisionApplicationService(RiskDecisionServiceImpl decisionService,
//                                                           EvidencePersistComponent evidencePersist,
//                                                           DecisionVersionResolver versionResolver,
//                                                           DecisionVariablePreparer variablePreparer,
//                                                           DecisionStrategyExecutor strategyExecutor,
//                                                           JsonMapper jsonMapper,
//                                                           DecisionResponseMapper responseMapper) {
//        return new DecisionApplicationService(decisionService,
//            context -> {
//                new DecisionInitComponent().execute(context);
//                new RequestValidateComponent(new DecisionRequestValidator()).execute(context);
//                new VersionResolveComponent(versionResolver).execute(context);
//                new VariablePrepareComponent(variablePreparer).execute(context);
//                new StrategyExecuteComponent(strategyExecutor).execute(context);
//                new DecisionArbitrateComponent(new DecisionArbitrator(new DecisionStateMapper(), jsonMapper)).execute(context);
//                evidencePersist.execute(context);
//            }, new DecisionRequestValidator(), new DecisionRequestFingerprint(jsonMapper), responseMapper);
//    }
//
//    @Bean
//    RiskEventServiceImpl riskEventService(RiskEventMapper eventMapper) {
//        return new RiskEventServiceImpl(eventMapper);
//    }
//
//    @Bean
//    RiskBehaviorViewService riskBehaviorViewService(RiskEventMapper eventMapper,
//                                                     RiskBehaviorViewMapper behaviorMapper,
//                                                     JsonMapper jsonMapper) {
//        return new RiskBehaviorViewService(eventMapper, behaviorMapper, jsonMapper);
//    }
//
//    @Bean
//    RiskCollectionEffectService riskCollectionEffectService(RiskAlertMapper alertMapper,
//                                                             RiskActionMapper actionMapper,
//                                                             RiskPostloanSampleMapper sampleMapper,
//                                                             RiskCollectionOutcomeMapper outcomeMapper,
//                                                             JsonMapper jsonMapper) {
//        return new RiskCollectionEffectService(alertMapper, actionMapper, sampleMapper, outcomeMapper, jsonMapper);
//    }
//
//    @Bean
//    RiskActionApplicationService riskActionApplicationService(RiskActionMapper actionMapper, JsonMapper jsonMapper) {
//        return new RiskActionApplicationService(actionMapper, jsonMapper);
//    }
//
//    @Bean
//    RiskPostloanService riskPostloanService(RiskAlertMapper alertMapper,
//                                             RiskActionApplicationService actionService,
//                                             RiskCollectionEffectService collectionEffectService,
//                                             JsonMapper jsonMapper) {
//        return new RiskPostloanService(alertMapper, actionService, collectionEffectService,
//            new PostloanStrategy(), jsonMapper);
//    }
//
//    @Bean
//    RiskEventInboundService riskEventInboundService(RiskEventServiceImpl eventService,
//                                                     RiskEventMapper eventMapper,
//                                                     RiskBehaviorViewService behaviorViewService,
//                                                     RiskPostloanService postloanService) {
//        return new RiskEventInboundService(eventService, eventMapper, behaviorViewService, postloanService);
//    }
//
//    @Bean
//    RiskEventApplicationService riskEventApplicationService(RiskEventServiceImpl eventService,
//                                                             JsonMapper jsonMapper,
//                                                             RiskEventInboundService inboundService) {
//        return new RiskEventApplicationService(eventService, jsonMapper, inboundService);
//    }
//
//    @Bean
//    RemoteRiskServiceImpl remoteRiskService(DecisionApplicationService decisionApplicationService,
//                                             RiskEventApplicationService eventApplicationService) {
//        return new RemoteRiskServiceImpl(decisionApplicationService, eventApplicationService,
//            org.mockito.Mockito.mock(RiskSupplementCommandService.class));
//    }
//
//    @Bean
//    ControlledRemoteRiskService controlledRemoteRiskService(RemoteRiskServiceImpl delegate) {
//        return new ControlledRemoteRiskService(delegate);
//    }
//
//    @Bean
//    DubboRiskServiceImpl riskService(ControlledRemoteRiskService remoteRiskService) {
//        DubboRiskServiceImpl service = new DubboRiskServiceImpl();
//        ReflectionTestUtils.setField(service, "remoteRiskService", remoteRiskService);
//        return service;
//    }
//
//    @Bean
//    RiskDecisionRequestFactory riskDecisionRequestFactory(CreditContractMapper contractMapper,
//                                                           CreditLineMapper lineMapper,
//                                                           CreditProductMapper productMapper,
//                                                           CreditApplyMapper applyMapper) {
//        return new RiskDecisionRequestFactory(contractMapper, lineMapper, productMapper, applyMapper);
//    }
//
//    @Bean
//    CreditOutboxEventServiceImpl creditOutboxEventService(CreditOutboxEventMapper outboxMapper,
//                                                           RiskDecisionRequestFactory requestFactory,
//                                                           JsonMapper jsonMapper) {
//        return new CreditOutboxEventServiceImpl(outboxMapper, requestFactory, jsonMapper);
//    }
//
//    @Bean
//    CreditLineServiceImpl creditLineService(CreditLineMapper lineMapper, CreditLineLogMapper lineLogMapper,
//                                            IBizStatusLogService bizStatusLogService) {
//        return new CreditLineServiceImpl(lineMapper, lineLogMapper, bizStatusLogService);
//    }
//
//    @Bean
//    LoanContractServiceImpl loanContractService(LoanContractMapper loanContractMapper) {
//        return new LoanContractServiceImpl(loanContractMapper);
//    }
//
//    @Bean
//    ApproveLogServiceImpl approveLogService(ApproveLogMapper approveLogMapper) {
//        return new ApproveLogServiceImpl(approveLogMapper);
//    }
//
//    @Bean
//    MallNotifyService mallNotifyService(CreditOutboxEventServiceImpl outboxEventService) {
//        return new MallNotifyService(outboxEventService);
//    }
//
//    @Bean
//    FaultInjectingCreditApplyService creditApplyService(CreditApplyMapper applyMapper,
//                                                         CreditContractMapper contractMapper,
//                                                         CreditLineMapper lineMapper,
//                                                         CreditProductMapper productMapper,
//                                                         ApproveLogServiceImpl approveLogService,
//                                                         MallNotifyService mallNotifyService,
//                                                         LoanContractServiceImpl loanContractService,
//                                                         CreditFlowChainExecutor flowChainExecutor,
//                                                         IBizStatusLogService bizStatusLogService) {
//        return new FaultInjectingCreditApplyService(applyMapper, contractMapper, lineMapper, productMapper,
//            approveLogService, new RiskSuggestionValidator(), mallNotifyService, loanContractService,
//            flowChainExecutor, bizStatusLogService);
//    }
//
//    @Bean
//    LoanApplyServiceImpl loanApplyService(LoanApplyMapper applyMapper,
//                                          LoanContractMapper loanContractMapper,
//                                          RepayScheduleMapper scheduleMapper,
//                                          CreditProductMapper productMapper,
//                                          CreditLineServiceImpl lineService,
//                                          DubboRiskServiceImpl riskService,
//                                          RiskDecisionRequestFactory requestFactory,
//                                          CreditLineMapper lineMapper,
//                                          CreditContractMapper creditContractMapper,
//                                          ApproveLogServiceImpl approveLogService,
//                                          CreditOutboxEventServiceImpl outboxEventService,
//                                          MallNotifyService mallNotifyService,
//                                          CreditFlowChainExecutor flowChainExecutor,
//                                          IBizStatusLogService bizStatusLogService,
//                                          RepayPlanEngine repayPlanEngine,
//                                          PaymentApplicationServiceImpl paymentApplicationService) {
//        return new LoanApplyServiceImpl(applyMapper, loanContractMapper, scheduleMapper, productMapper,
//            lineService, repayPlanEngine, riskService, requestFactory,
//            lineMapper, creditContractMapper, approveLogService, outboxEventService, mallNotifyService,
//            flowChainExecutor, bizStatusLogService, paymentApplicationService);
//    }
//
//    @Bean
//    RepayApplyServiceImpl repayApplyService(RepayApplyMapper applyMapper,
//                                            RepayScheduleMapper scheduleMapper,
//                                            RepayRecordMapper recordMapper,
//                                            LoanContractMapper loanContractMapper,
//                                            CreditLineServiceImpl lineService,
//                                            CreditOutboxEventServiceImpl outboxEventService,
//                                            CreditFlowChainExecutor flowChainExecutor,
//                                            IBizStatusLogService bizStatusLogService,
//                                            WriteOffEngine writeOffEngine,
//                                            PaymentApplicationServiceImpl paymentApplicationService,
//                                            RepaymentPostingService repaymentPostingService) {
//        return new RepayApplyServiceImpl(applyMapper, bizStatusLogService,
//            paymentApplicationService, repaymentPostingService);
//    }
//
//    @Bean
//    RepayScheduleServiceImpl repayScheduleService(RepayScheduleMapper scheduleMapper,
//                                                  LoanContractMapper loanContractMapper,
//                                                  CreditOutboxEventServiceImpl outboxEventService,
//                                                  CreditFlowChainExecutor flowChainExecutor,
//                                                  IBizStatusLogService bizStatusLogService) {
//        return new RepayScheduleServiceImpl(scheduleMapper, loanContractMapper, outboxEventService,
//            flowChainExecutor, bizStatusLogService);
//    }
//
//    @Bean
//    CollectionRecordServiceImpl collectionRecordService(CollectionRecordMapper collectionRecordMapper,
//                                                        CreditOutboxEventServiceImpl outboxEventService,
//                                                        CreditFlowChainExecutor flowChainExecutor,
//                                                        IBizStatusLogService bizStatusLogService) {
//        return new CollectionRecordServiceImpl(collectionRecordMapper, outboxEventService,
//            flowChainExecutor, bizStatusLogService);
//    }
//
//    @Bean
//    CreditRiskActionServiceImpl creditRiskActionService(CreditRiskActionMapper actionMapper,
//                                                        CreditLineServiceImpl lineService,
//                                                        CollectionRecordServiceImpl collectionRecordService,
//                                                        JsonMapper jsonMapper,
//                                                        IBizStatusLogService bizStatusLogService) {
//        return new CreditRiskActionServiceImpl(actionMapper, lineService, collectionRecordService, jsonMapper,
//            bizStatusLogService);
//    }
//
//    @Bean
//    CreditRiskEventDeliveryService creditRiskEventDeliveryService(CreditOutboxEventServiceImpl outboxService,
//                                                                  DubboRiskServiceImpl riskService,
//                                                                  JsonMapper jsonMapper) {
//        return new CreditRiskEventDeliveryService(outboxService, riskService, jsonMapper);
//    }
//
//    @Bean
//    CreditRiskDecisionService creditRiskDecisionService(CreditOutboxEventServiceImpl outboxService,
//                                                        DubboRiskServiceImpl riskService,
//                                                        FaultInjectingCreditApplyService creditApplyService,
//                                                        LoanApplyServiceImpl loanApplyService,
//                                                        CreditApplyMapper creditApplyMapper,
//                                                        LoanApplyMapper loanApplyMapper,
//                                                        JsonMapper jsonMapper) {
//        return new CreditRiskDecisionService(outboxService, riskService, creditApplyService, loanApplyService,
//            creditApplyMapper, loanApplyMapper, jsonMapper);
//    }
//
//    @Bean
//    ICustomerInfoService customerInfoService() {
//        ICustomerInfoService service = Mockito.mock(ICustomerInfoService.class);
//        Mockito.when(service.reuseOrCreate(Mockito.any())).thenAnswer(invocation -> {
//            CustomerInfo customer = new CustomerInfo();
//            customer.setCustomerId(1001L);
//            return customer;
//        });
//        return service;
//    }
//
//    @Bean
//    ICreditIntakeExtraService creditIntakeExtraService() {
//        return Mockito.mock(ICreditIntakeExtraService.class);
//    }
//
//    @Bean
//    CreditIntakeServiceImpl creditIntakeService(ICustomerInfoService customerInfoService,
//                                                CreditApplyMapper applyMapper,
//                                                CreditCustomerMapper customerMapper,
//                                                CreditApplyPayloadMapper payloadMapper,
//                                                CreditCustomerEmploymentMapper employmentMapper,
//                                                CreditCustomerAddressMapper addressMapper,
//                                                CreditCustomerBankMapper bankMapper,
//                                                CreditCustomerDocumentMapper documentMapper,
//                                                CreditCustomerDeviceMapper deviceMapper,
//                                                CreditCustomerBuroMapper buroMapper,
//                                                JsonMapper jsonMapper,
//                                                ICreditIntakeExtraService extraService,
//                                                CreditOutboxEventServiceImpl outboxService,
//                                                CreditRiskDecisionService riskDecisionService,
//                                                CreditFlowChainExecutor flowChainExecutor,
//                                                IBizStatusLogService bizStatusLogService) {
//        return new CreditIntakeServiceImpl(customerInfoService, applyMapper, customerMapper, payloadMapper,
//            org.mockito.Mockito.mock(CreditInstallmentIntakeMapper.class),
//            employmentMapper, addressMapper, bankMapper, documentMapper, deviceMapper, buroMapper,
//            jsonMapper, extraService, outboxService, riskDecisionService, flowChainExecutor, bizStatusLogService);
//    }
//
//    @Bean
//    RemoteCreditServiceImpl remoteCreditService(CreditLineServiceImpl creditLineService,
//                                                LoanContractServiceImpl loanContractService,
//                                                FaultInjectingCreditApplyService creditApplyService,
//                                                CreditIntakeServiceImpl creditIntakeService,
//                                                CreditRiskActionServiceImpl creditRiskActionService,
//                                                LoanApplyServiceImpl loanApplyService) {
//        return new RemoteCreditServiceImpl(creditLineService, loanContractService, creditApplyService,
//            creditIntakeService, creditRiskActionService, loanApplyService,
//            org.mockito.Mockito.mock(IIdentityVerificationService.class),
//            org.mockito.Mockito.mock(IInstallmentJourneyService.class));
//    }
//
//    @Bean
//    ControlledRemoteCreditService controlledRemoteCreditService(RemoteCreditServiceImpl delegate) {
//        return new ControlledRemoteCreditService(delegate);
//    }
//
//    /** 只注入失败，不替换任何业务决策或信贷副作用。 */
//    public static final class ControlledRemoteRiskService implements RemoteRiskService {
//        private final RemoteRiskService delegate;
//        private final AtomicInteger evaluationFailures = new AtomicInteger();
//        private final AtomicInteger evaluationCalls = new AtomicInteger();
//
//        ControlledRemoteRiskService(RemoteRiskService delegate) {
//            this.delegate = delegate;
//        }
//
//        public void failNextEvaluation() {
//            evaluationFailures.incrementAndGet();
//        }
//
//        public int evaluationCalls() {
//            return evaluationCalls.get();
//        }
//
//        public void reset() {
//            evaluationFailures.set(0);
//            evaluationCalls.set(0);
//        }
//
//        @Override
//        public String ping() {
//            return delegate.ping();
//        }
//
//        @Override
//        public RemoteRiskDecisionVo evaluate(RemoteRiskDecisionBo request) {
//            evaluationCalls.incrementAndGet();
//            if (evaluationFailures.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
//                throw new ServiceException("injected risk evaluation failure");
//            }
//            request.getContextSnapshot().putIfAbsent("offlineDataVersion", "H2-OFFLINE-V1");
//            return delegate.evaluate(request);
//        }
//
//        @Override
//        public RemoteRiskDecisionVo getDecision(String sceneCode, String requestId) {
//            return delegate.getDecision(sceneCode, requestId);
//        }
//
//        @Override
//        public RemoteRiskSupplementResultVo submitSupplement(RemoteRiskSupplementSubmitBo request) {
//            return delegate.submitSupplement(request);
//        }
//
//        @Override
//        public RemoteRiskSupplementResultVo getSupplement(String sceneCode, Long decisionId, Long customerId,
//                                                           String requestId) {
//            return delegate.getSupplement(sceneCode, decisionId, customerId, requestId);
//        }
//
//        @Override
//        public List<RemoteRiskEventReceipt> ingestEventBatch(List<RemoteRiskEventBo> events) {
//            return delegate.ingestEventBatch(events);
//        }
//    }
//
//    /** 可模拟最终回执丢失；查询仍返回 credit 已提交的真实回执。 */
//    public static final class ControlledRemoteCreditService implements RemoteCreditService {
//        private final RemoteCreditService delegate;
//        private final AtomicInteger executeCalls = new AtomicInteger();
//        private volatile boolean returnProcessingOnce;
//
//        ControlledRemoteCreditService(RemoteCreditService delegate) {
//            this.delegate = delegate;
//        }
//
//        public void returnProcessingOnce() {
//            returnProcessingOnce = true;
//        }
//
//        public int executeCalls() {
//            return executeCalls.get();
//        }
//
//        public void reset() {
//            returnProcessingOnce = false;
//            executeCalls.set(0);
//        }
//
//        @Override
//        public String ping() {
//            return delegate.ping();
//        }
//
//        @Override
//        public RemoteCreditLine getLineByContractId(Long creditContractId) {
//            return delegate.getLineByContractId(creditContractId);
//        }
//
//        @Override
//        public RemoteLoanContract getLoanByBillNo(String billNo) {
//            return delegate.getLoanByBillNo(billNo);
//        }
//
//        @Override
//        public RemoteApplyResult applyCredit(RemoteApplyMessage message) {
//            return delegate.applyCredit(message);
//        }
//
//        @Override
//        public RemoteCreditActionVo executeRiskAction(RemoteCreditActionBo command) {
//            executeCalls.incrementAndGet();
//            RemoteCreditActionVo actual = delegate.executeRiskAction(command);
//            if (returnProcessingOnce) {
//                returnProcessingOnce = false;
//                RemoteCreditActionVo processing = new RemoteCreditActionVo();
//                processing.setActionRequestId(command.getActionRequestId());
//                processing.setActionType(command.getActionType());
//                processing.setStatus("PROCESSING");
//                return processing;
//            }
//            return actual;
//        }
//
//        @Override
//        public RemoteCreditActionVo getRiskAction(String actionRequestId) {
//            return delegate.getRiskAction(actionRequestId);
//        }
//
//        @Override
//        public RemoteCreditActionVo cancelInstallmentCredit(RemoteCreditCancelBo request) {
//            return delegate.cancelInstallmentCredit(request);
//        }
//
//        @Override
//        public RemoteLoanApplyVo applyLoan(RemoteLoanApplyBo request) {
//            return delegate.applyLoan(request);
//        }
//
//        @Override
//        public RemoteLoanApplyVo getLoanApply(String mallOrderNo, String loanRequestId) {
//            return delegate.getLoanApply(mallOrderNo, loanRequestId);
//        }
//    }
//
//    /** 首次最终风险回写前失败，后续技术失败回写与补偿仍走真实实现。 */
//    public static class FaultInjectingCreditApplyService extends CreditApplyServiceImpl {
//        private final AtomicInteger riskWritebackFailures = new AtomicInteger();
//
//        FaultInjectingCreditApplyService(CreditApplyMapper applyMapper, CreditContractMapper contractMapper,
//                                         CreditLineMapper lineMapper, CreditProductMapper productMapper,
//                                         ApproveLogServiceImpl approveLogService, RiskSuggestionValidator validator,
//                                         MallNotifyService mallNotifyService, ILoanContractService loanContractService,
//                                         CreditFlowChainExecutor flowChainExecutor,
//                                         IBizStatusLogService bizStatusLogService) {
//            super(applyMapper, contractMapper, lineMapper, productMapper, approveLogService, validator,
//                mallNotifyService, loanContractService, flowChainExecutor, bizStatusLogService);
//        }
//
//        public void failNextRiskWriteback() {
//            riskWritebackFailures.incrementAndGet();
//        }
//
//        @Override
//        @Transactional(rollbackFor = Exception.class)
//        public void applyRiskResult(Long applyId, com.folypay.credit.core.RiskResult result) {
//            if (result != null && result.getDecisionId() != null && !"FAIL".equals(result.getProcessStatus())
//                && riskWritebackFailures.getAndUpdate(value -> Math.max(0, value - 1)) > 0) {
//                throw new ServiceException("injected credit risk writeback failure");
//            }
//            super.applyRiskResult(applyId, result);
//        }
//    }
//}
