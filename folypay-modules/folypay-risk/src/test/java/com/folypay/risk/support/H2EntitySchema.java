//package com.folypay.risk.support;
//
//import com.baomidou.mybatisplus.annotation.IdType;
//import com.baomidou.mybatisplus.annotation.TableField;
//import com.baomidou.mybatisplus.annotation.TableId;
//import com.baomidou.mybatisplus.annotation.TableName;
//import com.folypay.credit.domain.ApproveLog;
//import com.folypay.credit.domain.BizStatusLog;
//import com.folypay.credit.domain.CollectionRecord;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditApplyPayload;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditCustomer;
//import com.folypay.credit.domain.CreditCustomerBuro;
//import com.folypay.credit.domain.CreditCustomerDevice;
//import com.folypay.credit.domain.CreditCustomerBank;
//import com.folypay.credit.domain.CreditPaymentAttempt;
//import com.folypay.credit.domain.CreditPaymentEvent;
//import com.folypay.credit.domain.CreditPaymentOrder;
//import com.folypay.credit.domain.CreditPaymentReconAction;
//import com.folypay.credit.domain.CreditPaymentReconBatch;
//import com.folypay.credit.domain.CreditPaymentReconDiff;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditLineLog;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.CreditRiskAction;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.domain.RepayApply;
//import com.folypay.credit.domain.RepayRecord;
//import com.folypay.credit.domain.RepaySchedule;
//import com.folypay.risk.domain.RiskAction;
//import com.folypay.risk.domain.RiskAlert;
//import com.folypay.risk.domain.RiskBehaviorView;
//import com.folypay.risk.domain.RiskCollectionOutcome;
//import com.folypay.risk.domain.RiskEvent;
//import com.folypay.risk.domain.RiskModel;
//import com.folypay.risk.domain.RiskModelValidation;
//import com.folypay.risk.domain.RiskModelVersion;
//import com.folypay.risk.domain.RiskPostloanSample;
//import com.folypay.risk.domain.RiskStrategy;
//import com.folypay.risk.domain.RiskStrategyRelease;
//import com.folypay.risk.domain.RiskStrategyVersion;
//import com.folypay.risk.domain.RiskVariable;
//import com.folypay.risk.domain.RiskVariableSet;
//import com.folypay.risk.domain.RiskVariableSetItem;
//import com.folypay.risk.domain.RiskVariableVersion;
//import org.springframework.core.io.ClassPathResource;
//import org.springframework.jdbc.core.JdbcTemplate;
//import org.springframework.jdbc.datasource.init.ScriptUtils;
//
//import javax.sql.DataSource;
//import java.lang.reflect.Field;
//import java.lang.reflect.Modifier;
//import java.math.BigDecimal;
//import java.time.LocalDate;
//import java.time.LocalDateTime;
//import java.util.ArrayList;
//import java.util.List;
//
///** 仅用于离线验收的 H2 实体表结构和业务唯一约束。 */
//public final class H2EntitySchema {
//
//    private static final List<Class<?>> ENTITY_TYPES = List.of(
//        CreditProduct.class, CreditApply.class, CreditCustomer.class, CreditApplyPayload.class, BizStatusLog.class,
//        CreditCustomerDevice.class, CreditCustomerBank.class, CreditCustomerBuro.class, CreditOutboxEvent.class,
//        CreditPaymentOrder.class, CreditPaymentAttempt.class, CreditPaymentEvent.class,
//        CreditPaymentReconBatch.class, CreditPaymentReconDiff.class, CreditPaymentReconAction.class,
//        CreditContract.class, CreditLine.class, CreditLineLog.class, ApproveLog.class,
//        LoanApply.class, LoanContract.class, RepaySchedule.class, RepayApply.class, RepayRecord.class,
//        CollectionRecord.class, CreditRiskAction.class, RiskEvent.class, RiskBehaviorView.class,
//        RiskAlert.class, RiskAction.class, RiskCollectionOutcome.class, RiskPostloanSample.class,
//        RiskStrategy.class, RiskStrategyVersion.class, RiskStrategyRelease.class,
//        RiskVariable.class, RiskVariableVersion.class, RiskVariableSet.class, RiskVariableSetItem.class,
//        RiskModel.class, RiskModelVersion.class, RiskModelValidation.class);
//
//    private H2EntitySchema() {
//    }
//
//    public static void reset(DataSource dataSource) throws Exception {
//        JdbcTemplate jdbcTemplate = new JdbcTemplate(dataSource);
//        jdbcTemplate.execute("DROP ALL OBJECTS");
//        try (var connection = dataSource.getConnection()) {
//            ScriptUtils.executeSqlScript(connection, new ClassPathResource("risk-evidence-h2.sql"));
//        }
//        for (Class<?> entityType : ENTITY_TYPES) {
//            createTable(jdbcTemplate, entityType);
//        }
//        List<String> constraints = List.of(
//            "ALTER TABLE credit_apply_payload ADD CONSTRAINT uk_h2_intake_seq UNIQUE (seq_no)",
//            "ALTER TABLE credit_outbox_event ADD CONSTRAINT uk_h2_credit_outbox_event UNIQUE (event_id)",
//            "ALTER TABLE credit_outbox_event ADD CONSTRAINT uk_h2_credit_outbox_request UNIQUE (scene_code, request_id, event_type)",
//            "ALTER TABLE credit_payment_order ADD CONSTRAINT uk_h2_payment_no UNIQUE (payment_no)",
//            "ALTER TABLE credit_payment_order ADD CONSTRAINT uk_h2_payment_request UNIQUE (payment_type, business_request_no)",
//            "ALTER TABLE credit_payment_attempt ADD CONSTRAINT uk_h2_payment_attempt_req UNIQUE (request_no)",
//            "ALTER TABLE credit_contract ADD CONSTRAINT uk_h2_credit_contract_apply UNIQUE (apply_id)",
//            "ALTER TABLE credit_line ADD CONSTRAINT uk_h2_credit_line_contract UNIQUE (credit_contract_id)",
//            "ALTER TABLE loan_contract ADD CONSTRAINT uk_h2_loan_contract_apply UNIQUE (loan_apply_id)",
//            "ALTER TABLE collection_record ADD CONSTRAINT uk_h2_collection_action UNIQUE (risk_action_request_id)",
//            "ALTER TABLE credit_risk_action ADD CONSTRAINT uk_h2_credit_action_request UNIQUE (action_request_id)",
//            "ALTER TABLE risk_event ADD CONSTRAINT uk_h2_risk_event_id UNIQUE (event_id)",
//            "ALTER TABLE risk_behavior_view ADD CONSTRAINT uk_h2_behavior_time UNIQUE (loan_contract_id, as_of_time)",
//            "ALTER TABLE risk_alert ADD CONSTRAINT uk_h2_alert_no UNIQUE (alert_no)",
//            "ALTER TABLE risk_action ADD CONSTRAINT uk_h2_risk_action_request UNIQUE (action_request_id)",
//            "ALTER TABLE risk_collection_outcome ADD CONSTRAINT uk_h2_collection_outcome UNIQUE (event_id, alert_id)",
//            "ALTER TABLE risk_sample ADD CONSTRAINT uk_h2_sample_no UNIQUE (sample_no)");
//        constraints.forEach(jdbcTemplate::execute);
//    }
//
//    private static void createTable(JdbcTemplate jdbcTemplate, Class<?> entityType) {
//        TableName tableName = entityType.getAnnotation(TableName.class);
//        if (tableName == null) {
//            throw new IllegalArgumentException("缺少@TableName: " + entityType.getName());
//        }
//        List<Field> fields = new ArrayList<>();
//        for (Class<?> type = entityType; type != null && type != Object.class; type = type.getSuperclass()) {
//            for (Field field : type.getDeclaredFields()) {
//                if (Modifier.isStatic(field.getModifiers()) || Modifier.isTransient(field.getModifiers())) {
//                    continue;
//                }
//                TableField tableField = field.getAnnotation(TableField.class);
//                if (tableField != null && !tableField.exist()) {
//                    continue;
//                }
//                fields.add(field);
//            }
//        }
//        List<String> columns = fields.stream().map(H2EntitySchema::columnDefinition).toList();
//        jdbcTemplate.execute("CREATE TABLE " + tableName.value() + " (" + String.join(", ", columns) + ")");
//    }
//
//    private static String columnDefinition(Field field) {
//        TableId tableId = field.getAnnotation(TableId.class);
//        TableField tableField = field.getAnnotation(TableField.class);
//        String column = tableId != null && !tableId.value().isBlank() ? tableId.value()
//            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
//        String sqlType = sqlType(field.getType(), field.getName());
//        StringBuilder definition = new StringBuilder(column).append(' ').append(sqlType);
//        if (tableId != null) {
//            if (tableId.type() == IdType.AUTO) {
//                definition.append(" AUTO_INCREMENT");
//            }
//            definition.append(" PRIMARY KEY");
//        }
//        if ("delFlag".equals(field.getName())) {
//            definition.append(" DEFAULT '0'");
//        } else if ("version".equals(field.getName())) {
//            definition.append(" DEFAULT 0");
//        }
//        return definition.toString();
//    }
//
//    private static String sqlType(Class<?> type, String fieldName) {
//        if (type == Long.class || type == long.class) {
//            return "BIGINT";
//        }
//        if (type == Integer.class || type == int.class) {
//            return "INT";
//        }
//        if (type == BigDecimal.class) {
//            return "DECIMAL(38,10)";
//        }
//        if (type == LocalDateTime.class || type == LocalDate.class) {
//            return "TIMESTAMP";
//        }
//        if (type == Boolean.class || type == boolean.class) {
//            return "BOOLEAN";
//        }
//        if (type == String.class) {
//            return "delFlag".equals(fieldName) ? "CHAR(1)" : "VARCHAR(10000)";
//        }
//        throw new IllegalArgumentException("不支持的H2测试字段类型: " + type.getName());
//    }
//
//    private static String underscore(String value) {
//        return value.replaceAll("([a-z])([A-Z])", "$1_$2").toLowerCase();
//    }
//}
