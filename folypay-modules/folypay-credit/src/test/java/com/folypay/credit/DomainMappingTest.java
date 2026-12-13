package com.folypay.credit;

import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import com.folypay.common.encrypt.annotation.EncryptField;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.*;
import com.folypay.credit.mapper.*;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 新表领域映射结构校验(表名/敏感字段加密/逻辑删除/Mapper继承)
 * 注: 真实数据库CRUD与加解密执行需在具备数据库的环境验证
 *
 * @author xiongdun
 * @since 2026/12/13
 */
class DomainMappingTest {

    private void assertEncrypt(Class<?> clazz, String field) {
        try {
            assertNotNull(clazz.getDeclaredField(field).getAnnotation(EncryptField.class),
                clazz.getSimpleName() + "." + field + " 应有 @EncryptField");
        } catch (NoSuchFieldException e) {
            fail(clazz.getSimpleName() + " 缺少字段 " + field);
        }
    }

    private void assertLogicDelete(Class<?> clazz) {
        try {
            assertNotNull(clazz.getDeclaredField("delFlag").getAnnotation(TableLogic.class),
                clazz.getSimpleName() + " 应有 @TableLogic delFlag");
        } catch (NoSuchFieldException e) {
            fail(clazz.getSimpleName() + " 缺少 delFlag");
        }
    }

    private void assertTableName(Class<?> clazz, String table) {
        TableName annotation = clazz.getAnnotation(TableName.class);
        assertNotNull(annotation, clazz.getSimpleName() + " 应有 @TableName");
        assertEquals(table, annotation.value());
    }

    @Test
    void sensitiveFieldsEncrypted() {
        assertEncrypt(CustomerInfo.class, "documentNumber");
        assertEncrypt(CustomerInfo.class, "curp");
        assertEncrypt(CustomerInfo.class, "mobile");
        assertEncrypt(CreditCustomerBank.class, "clabe");
        assertEncrypt(CreditCustomerBank.class, "debitCardNo");
        assertEncrypt(CreditCustomerDevice.class, "deviceId");
        assertEncrypt(CreditCustomerDevice.class, "imei");
        Class<?>[] details = {CreditCustomerEmployment.class, CreditCustomerAddress.class,
            CreditCustomerBank.class, CreditCustomerDocument.class, CreditCustomerDevice.class, CreditCustomerBuro.class};
        for (Class<?> c : details) {
            assertEncrypt(c, "documentNumber");
        }
    }

    @Test
    void logicDeleteAndTableName() {
        assertLogicDelete(CustomerInfo.class);
        assertLogicDelete(CreditApplyPayload.class);
        assertLogicDelete(CreditCustomer.class);
        assertTableName(CustomerInfo.class, "customer_info");
        assertTableName(CreditApplyPayload.class, "credit_apply_payload");
        assertTableName(CreditCustomerEmployment.class, "credit_customer_employment");
        assertTableName(CreditCustomerAddress.class, "credit_customer_address");
        assertTableName(CreditCustomerBank.class, "credit_customer_bank");
        assertTableName(CreditCustomerDocument.class, "credit_customer_document");
        assertTableName(CreditCustomerDevice.class, "credit_customer_device");
        assertTableName(CreditCustomerBuro.class, "credit_customer_buro");
    }

    @Test
    void mappersExtendBaseMapperPlus() {
        Class<?>[] mappers = {CustomerInfoMapper.class, CreditApplyPayloadMapper.class, CreditCustomerEmploymentMapper.class,
            CreditCustomerAddressMapper.class, CreditCustomerBankMapper.class, CreditCustomerDocumentMapper.class,
            CreditCustomerDeviceMapper.class, CreditCustomerBuroMapper.class};
        for (Class<?> m : mappers) {
            assertTrue(BaseMapperPlus.class.isAssignableFrom(m), m.getSimpleName() + " 应继承 BaseMapperPlus");
        }
    }

}
