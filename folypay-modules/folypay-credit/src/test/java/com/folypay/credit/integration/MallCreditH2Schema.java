//package com.folypay.credit.integration;
//
//import com.baomidou.mybatisplus.annotation.TableField;
//import com.baomidou.mybatisplus.annotation.TableId;
//import com.baomidou.mybatisplus.annotation.TableName;
//import com.folypay.credit.domain.ApproveLog;
//import com.folypay.credit.domain.CreditApply;
//import com.folypay.credit.domain.CreditApplyVersion;
//import com.folypay.credit.domain.CreditApprovedOffer;
//import com.folypay.credit.domain.CreditContract;
//import com.folypay.credit.domain.CreditCustomerConsent;
//import com.folypay.credit.domain.CreditInstallmentCommand;
//import com.folypay.credit.domain.CreditLine;
//import com.folypay.credit.domain.CreditLineLog;
//import com.folypay.credit.domain.CreditProduct;
//import com.folypay.credit.domain.CreditCustomerBank;
//import com.folypay.credit.domain.CreditOutboxEvent;
//import com.folypay.credit.domain.CreditPaymentAttempt;
//import com.folypay.credit.domain.CreditPaymentEvent;
//import com.folypay.credit.domain.CreditPaymentOrder;
//import com.folypay.credit.domain.CreditPaymentReconAction;
//import com.folypay.credit.domain.CreditPaymentReconBatch;
//import com.folypay.credit.domain.CreditPaymentReconDiff;
//import com.folypay.credit.domain.LoanApply;
//import com.folypay.credit.domain.LoanContract;
//import com.folypay.credit.domain.RepaySchedule;
//import com.folypay.credit.domain.RepayApply;
//import com.folypay.credit.domain.RepayRecord;
//import com.folypay.mall.domain.MallGoods;
//import com.folypay.mall.domain.MallOrder;
//import com.folypay.mall.domain.MallOrderItem;
//import org.springframework.jdbc.core.JdbcTemplate;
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
///** mall/credit 离线验收使用的 H2 实体表结构与生产唯一约束子集。 */
//final class MallCreditH2Schema {
//
//    private static final List<Class<?>> ENTITY_TYPES = List.of(
//        CreditProduct.class, CreditApply.class, CreditApplyVersion.class, CreditApprovedOffer.class,
//        CreditInstallmentCommand.class, CreditCustomerConsent.class, CreditContract.class, CreditLine.class, CreditLineLog.class,
//        ApproveLog.class, LoanApply.class, LoanContract.class, RepaySchedule.class, RepayApply.class, RepayRecord.class,
//        CreditCustomerBank.class, CreditOutboxEvent.class, CreditPaymentOrder.class, CreditPaymentAttempt.class,
//        CreditPaymentEvent.class, CreditPaymentReconBatch.class, CreditPaymentReconDiff.class,
//        CreditPaymentReconAction.class,
//        MallOrder.class, MallOrderItem.class, MallGoods.class);
//
//    private MallCreditH2Schema() {
//    }
//
//    static void reset(DataSource dataSource) {
//        JdbcTemplate jdbc = new JdbcTemplate(dataSource);
//        jdbc.execute("DROP ALL OBJECTS");
//        ENTITY_TYPES.forEach(type -> createTable(jdbc, type));
//        List<String> constraints = List.of(
//            "ALTER TABLE credit_contract ADD CONSTRAINT uk_h2_credit_contract_apply UNIQUE (apply_id)",
//            "ALTER TABLE credit_apply ADD CONSTRAINT uk_h2_credit_apply_version_key UNIQUE (versioned_business_key)",
//            "ALTER TABLE credit_line ADD CONSTRAINT uk_h2_credit_line_contract UNIQUE (credit_contract_id)",
//            "ALTER TABLE credit_apply_version ADD CONSTRAINT uk_h2_apply_version_request UNIQUE (request_id)",
//            "ALTER TABLE credit_apply_version ADD CONSTRAINT uk_h2_apply_version_no UNIQUE (apply_id, version_no)",
//            "ALTER TABLE credit_apply_version ADD CONSTRAINT uk_h2_apply_version_frozen UNIQUE (frozen_request_id)",
//            "ALTER TABLE credit_apply_version ADD CONSTRAINT uk_h2_apply_version_risk UNIQUE (risk_request_id)",
//            "ALTER TABLE credit_approved_offer ADD CONSTRAINT uk_h2_offer_no UNIQUE (offer_no)",
//            "ALTER TABLE credit_approved_offer ADD CONSTRAINT uk_h2_offer_version UNIQUE (apply_id, offer_version)",
//            "ALTER TABLE credit_installment_command ADD CONSTRAINT uk_h2_installment_command_request UNIQUE (request_id)",
//            "ALTER TABLE loan_apply ADD CONSTRAINT uk_h2_loan_apply_request UNIQUE (loan_request_id)",
//            "ALTER TABLE loan_contract ADD CONSTRAINT uk_h2_loan_contract_apply UNIQUE (loan_apply_id)",
//            "ALTER TABLE loan_contract ADD CONSTRAINT uk_h2_loan_contract_bill UNIQUE (bill_no)",
//            "ALTER TABLE mall_order ADD CONSTRAINT uk_h2_mall_order_no UNIQUE (order_no)",
//            "ALTER TABLE credit_payment_order ADD CONSTRAINT uk_h2_payment_no UNIQUE (payment_no)",
//            "ALTER TABLE credit_payment_order ADD CONSTRAINT uk_h2_payment_request UNIQUE (payment_type, business_request_no)",
//            "ALTER TABLE credit_payment_order ADD CONSTRAINT uk_h2_payment_trade UNIQUE (channel, merchant_id, channel_trade_no)",
//            "ALTER TABLE credit_payment_attempt ADD CONSTRAINT uk_h2_payment_attempt_no UNIQUE (payment_order_id, attempt_no)",
//            "ALTER TABLE credit_payment_attempt ADD CONSTRAINT uk_h2_payment_attempt_req UNIQUE (request_no)",
//            "ALTER TABLE credit_payment_event ADD CONSTRAINT uk_h2_payment_event UNIQUE (channel, event_id)",
//            "ALTER TABLE credit_payment_event ADD CONSTRAINT uk_h2_payment_nonce UNIQUE (channel, merchant_id, nonce)");
//        constraints.forEach(jdbc::execute);
//    }
//
//    private static void createTable(JdbcTemplate jdbc, Class<?> entityType) {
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
//        List<String> columns = fields.stream().map(MallCreditH2Schema::columnDefinition).toList();
//        jdbc.execute("CREATE TABLE " + tableName.value() + " (" + String.join(", ", columns) + ")");
//    }
//
//    private static String columnDefinition(Field field) {
//        TableId tableId = field.getAnnotation(TableId.class);
//        TableField tableField = field.getAnnotation(TableField.class);
//        String column = tableId != null && !tableId.value().isBlank() ? tableId.value()
//            : tableField != null && !tableField.value().isBlank() ? tableField.value() : underscore(field.getName());
//        StringBuilder definition = new StringBuilder(column).append(' ').append(sqlType(field.getType(), field.getName()));
//        if (tableId != null) {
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
