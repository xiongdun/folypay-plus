package com.folypay.mall.service.impl;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.credit.api.domain.apply.BankInfo;
import com.folypay.credit.api.domain.apply.ConsentInfo;
import com.folypay.credit.api.domain.apply.ContactInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.DocumentInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * 墨西哥客户正式进件资料校验,只校验资料本身,订单归属由调用方负责。
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Component
public class InstallmentProfileValidator {

    private static final String MOBILE_PATTERN = "^\\+52[1-9]\\d{9}$";
    private static final String CURP_PATTERN = "^[A-Z]{4}\\d{6}[HM][A-Z]{5}[A-Z0-9]\\d$";
    private static final String RFC_PATTERN = "^([A-ZÑ&]{4}\\d{6}[A-Z0-9]{3}|[A-ZÑ&]{3}\\d{6}[A-Z0-9]{3})$";
    private static final String INE_PATTERN = "^[A-Z0-9]{10,20}$";
    private static final Set<String> REQUIRED_DOCUMENTS = Set.of("INE_FRONT", "INE_BACK");

    public void validate(RemoteApplyMessage message) {
        if (message == null || message.getCustomerInfo() == null) {
            throw invalid("customerInfo", "客户基本资料不能为空");
        }
        CustomerBasicInfo customer = message.getCustomerInfo();
        customer.setMobile(normalizeMobile(customer.getMobile()));
        requireMatches("customerInfo.mobile", customer.getMobile(), MOBILE_PATTERN, "墨西哥手机号须为+52及10位号码");
        customer.setCurp(upper(customer.getCurp()));
        customer.setRfc(upper(customer.getRfc()));
        customer.setIne(upper(customer.getIne()));
        requireMatches("customerInfo.curp", customer.getCurp(), CURP_PATTERN, "CURP格式错误");
        requireMatches("customerInfo.rfc", customer.getRfc(), RFC_PATTERN, "RFC格式错误");
        requireMatches("customerInfo.ine", customer.getIne(), INE_PATTERN, "INE格式错误");
        if (StringUtils.isBlank(customer.getCustomerName())) {
            throw invalid("customerInfo.customerName", "客户姓名不能为空");
        }

        validateBanks(message.getBanks());
        validateContacts(message.getContacts(), customer.getMobile());
        validateDocuments(message.getDocuments());
        validateConsents(message.getConsents());
    }

    private void validateBanks(List<BankInfo> banks) {
        if (banks == null || banks.isEmpty()) {
            throw invalid("banks", "至少需要一个收款CLABE账户");
        }
        for (int i = 0; i < banks.size(); i++) {
            BankInfo bank = banks.get(i);
            String clabe = bank == null ? null : StringUtils.trim(bank.getClabe());
            if (bank == null || !isValidClabe(clabe)) {
                throw invalid("banks[" + i + "].clabe", "CLABE须为18位数字且校验位正确");
            }
            bank.setClabe(clabe);
        }
    }

    private void validateContacts(List<ContactInfo> contacts, String customerMobile) {
        if (contacts == null || contacts.stream().noneMatch(contact -> contact != null
            && "PERSONAL_REFERENCE".equals(contact.getContactRole()))) {
            throw invalid("contacts", "至少需要一个PERSONAL_REFERENCE联系人");
        }
        Set<String> contactMobiles = new HashSet<>();
        for (int i = 0; i < contacts.size(); i++) {
            ContactInfo contact = contacts.get(i);
            if (contact == null || StringUtils.isBlank(contact.getFirstName())) {
                throw invalid("contacts[" + i + "].firstName", "联系人姓名不能为空");
            }
            contact.setMobile(normalizeMobile(contact.getMobile()));
            requireMatches("contacts[" + i + "].mobile", contact.getMobile(), MOBILE_PATTERN,
                "联系人墨西哥手机号格式错误");
            if (customerMobile.equals(contact.getMobile()) || !contactMobiles.add(contact.getMobile())) {
                throw invalid("contacts[" + i + "].mobile", "联系人手机号不能与客户或其他联系人重复");
            }
            if ("PERSONAL_REFERENCE".equals(contact.getContactRole()) && !Boolean.TRUE.equals(contact.getInformed())) {
                throw invalid("contacts[" + i + "].informed", "推荐人须已知悉其信息被提供");
            }
        }
    }

    private void validateDocuments(List<DocumentInfo> documents) {
        Set<String> present = new HashSet<>();
        if (documents != null) {
            for (int i = 0; i < documents.size(); i++) {
                DocumentInfo document = documents.get(i);
                if (document == null || StringUtils.isBlank(document.getDocType())) {
                    throw invalid("documents[" + i + "].docType", "影像类型不能为空");
                }
                document.setDocType(document.getDocType().toUpperCase(Locale.ROOT));
                if (StringUtils.isBlank(document.getFileUrl())
                    || !document.getFileUrl().matches("^oss://[^\\s]+$")) {
                    throw invalid("documents[" + i + "].fileUrl", "仅支持oss://受控影像引用");
                }
                BigDecimal quality = document.getQualityScore();
                if (quality != null && (quality.compareTo(BigDecimal.ZERO) < 0
                    || quality.compareTo(BigDecimal.ONE) > 0)) {
                    throw invalid("documents[" + i + "].qualityScore", "影像质量分须在0到1之间");
                }
                present.add(document.getDocType());
            }
        }
        for (String required : REQUIRED_DOCUMENTS) {
            if (!present.contains(required)) {
                throw invalid("documents[" + required + "].fileUrl", "缺少必需影像引用:" + required);
            }
        }
    }

    private void validateConsents(List<ConsentInfo> consents) {
        if (consents == null || consents.isEmpty()) {
            throw invalid("consents", "正式进件至少需要一项有效授权");
        }
        for (int i = 0; i < consents.size(); i++) {
            ConsentInfo consent = consents.get(i);
            if (consent == null || StringUtils.isBlank(consent.getConsentType())
                || StringUtils.isBlank(consent.getNoticeVersion()) || StringUtils.isBlank(consent.getConsentMethod())
                || consent.getConsentTime() == null) {
                throw invalid("consents[" + i + "]", "授权类型、告知版本、授权方式和时间均不能为空");
            }
            if ("EXPRESS_WRITTEN".equals(consent.getConsentMethod()) && StringUtils.isBlank(consent.getEvidence())) {
                throw invalid("consents[" + i + "].evidence", "明示书面授权必须提供证据引用");
            }
        }
    }

    /** CLABE使用3、7、1循环权重校验第18位。 */
    static boolean isValidClabe(String clabe) {
        if (clabe == null || !clabe.matches("\\d{18}")) {
            return false;
        }
        int[] weights = {3, 7, 1};
        int sum = 0;
        for (int i = 0; i < 17; i++) {
            sum += Character.digit(clabe.charAt(i), 10) * weights[i % 3];
        }
        int check = (10 - sum % 10) % 10;
        return check == Character.digit(clabe.charAt(17), 10);
    }

    private void requireMatches(String field, String value, String pattern, String message) {
        if (value == null || !value.matches(pattern)) {
            throw invalid(field, message);
        }
    }

    private String normalizeMobile(String mobile) {
        return mobile == null ? null : mobile.replaceAll("[\\s-]", "");
    }

    private String upper(String value) {
        return value == null ? null : StringUtils.trim(value).toUpperCase(Locale.ROOT);
    }

    private ServiceException invalid(String field, String message) {
        return new ServiceException(field + ": " + message);
    }
}
