package com.folypay.risk.service;

import com.folypay.common.core.exception.ServiceException;
import com.folypay.risk.domain.RiskListInstitutionDim;
import com.folypay.risk.domain.RiskListProductDim;
import com.folypay.risk.mapper.RiskListInstitutionDimMapper;
import com.folypay.risk.mapper.RiskListProductDimMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertAll;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

@DisplayName("名单机构/产品维表维护、历史版本与产品相似度")
class RiskListDimensionServiceTest {

    private final Map<String, RiskListInstitutionDim> institutions = new LinkedHashMap<>();
    private final Map<String, RiskListProductDim> products = new LinkedHashMap<>();
    private RiskListDimensionService service;

    @BeforeEach
    void setUp() {
        RiskListInstitutionDimMapper institutionMapper = mock(RiskListInstitutionDimMapper.class);
        RiskListProductDimMapper productMapper = mock(RiskListProductDimMapper.class);
        when(institutionMapper.selectByCode(any())).thenAnswer(invocation ->
            institutions.get(invocation.getArgument(0)));
        when(institutionMapper.insert(any(RiskListInstitutionDim.class))).thenAnswer(invocation -> {
            RiskListInstitutionDim row = invocation.getArgument(0);
            institutions.put(row.getInstitutionCode(), row);
            return 1;
        });
        when(institutionMapper.updateById(any(RiskListInstitutionDim.class))).thenAnswer(invocation -> {
            RiskListInstitutionDim row = invocation.getArgument(0);
            institutions.entrySet().removeIf(entry -> entry.getValue() == row);
            institutions.put(row.getInstitutionCode(), row);
            return 1;
        });
        when(institutionMapper.selectHistory(any())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return institutions.values().stream()
                .filter(row -> row.getInstitutionCode().equals(code)
                    || row.getInstitutionCode().startsWith(code + "#HIST#"))
                .sorted((a, b) -> Integer.compare(b.getVersionNo(), a.getVersionNo()))
                .toList();
        });
        when(productMapper.selectByCode(any())).thenAnswer(invocation ->
            products.get(invocation.getArgument(0)));
        when(productMapper.insert(any(RiskListProductDim.class))).thenAnswer(invocation -> {
            RiskListProductDim row = invocation.getArgument(0);
            products.put(row.getProductCode(), row);
            return 1;
        });
        when(productMapper.updateById(any(RiskListProductDim.class))).thenAnswer(invocation -> {
            RiskListProductDim row = invocation.getArgument(0);
            products.entrySet().removeIf(entry -> entry.getValue() == row);
            products.put(row.getProductCode(), row);
            return 1;
        });
        when(productMapper.selectHistory(any())).thenAnswer(invocation -> {
            String code = invocation.getArgument(0);
            return products.values().stream()
                .filter(row -> row.getProductCode().equals(code)
                    || row.getProductCode().startsWith(code + "#HIST#"))
                .sorted((a, b) -> Integer.compare(b.getVersionNo(), a.getVersionNo()))
                .toList();
        });
        service = new RiskListDimensionService(institutionMapper, productMapper);
    }

    @Test
    @DisplayName("机构维度维护保留历史版本并递增版本号")
    void shouldMaintainInstitutionDimensionWithHistory() {
        RiskListInstitutionDim first = institution("BANK_A", "Banco A", "HEAD", "BANK", "0.95");
        RiskListInstitutionDim savedV1 = service.saveInstitution(first);
        RiskListInstitutionDim second = institution("BANK_A", "Banco A 新", "MID", "BANK", "0.80");
        RiskListInstitutionDim savedV2 = service.saveInstitution(second);
        List<RiskListInstitutionDim> history = service.institutionHistory("BANK_A");

        assertAll(
            () -> assertEquals(1, savedV1.getVersionNo()),
            () -> assertNotNull(savedV1.getInstitutionId()),
            () -> assertEquals(2, savedV2.getVersionNo()),
            () -> assertEquals("BANK_A", savedV2.getInstitutionCode()),
            () -> assertEquals("MX", savedV2.getCountryCode()),
            () -> assertEquals(0, new BigDecimal("0.800000").compareTo(savedV2.getCredibilityScore())),
            () -> assertEquals(2, history.size()),
            () -> assertEquals(2, history.getFirst().getVersionNo()),
            () -> assertEquals("BANK_A", history.getFirst().getInstitutionCode()),
            () -> assertEquals(1, history.get(1).getVersionNo()),
            () -> assertEquals("BANK_A#HIST#1", history.get(1).getInstitutionCode()),
            () -> assertEquals("INACTIVE", history.get(1).getDimStatus())
        );
        assertThrows(ServiceException.class, () -> service.saveInstitution(
            institution("BAD", "Bad", "HEAD", "BANK", "1.5")));
    }

    @Test
    @DisplayName("产品维度维护保留历史版本并校验期限区间")
    void shouldMaintainProductDimensionWithHistory() {
        RiskListProductDim cash = product("CASH_A", "CASH", 30, 90, 1);
        service.saveProduct(cash);
        RiskListProductDim updated = product("CASH_A", "CASH", 30, 120, 1);
        RiskListProductDim savedV2 = service.saveProduct(updated);
        List<RiskListProductDim> history = service.productHistory("CASH_A");

        assertAll(
            () -> assertEquals(2, savedV2.getVersionNo()),
            () -> assertEquals(120, savedV2.getTermMax()),
            () -> assertEquals(2, history.size()),
            () -> assertEquals("CASH_A#HIST#1", history.get(1).getProductCode()),
            () -> assertEquals(90, history.get(1).getTermMax())
        );
        RiskListProductDim invalid = product("BAD_P", "CASH", 90, 30, 1);
        assertThrows(ServiceException.class, () -> service.saveProduct(invalid));
    }

    @Test
    @DisplayName("产品相似度按类型、期限与期数计算并对未知产品降权")
    void shouldCalculateProductSimilarity() {
        service.saveProduct(product("CASH_A", "CASH", 30, 90, 1));
        service.saveProduct(product("SHORT_A", "SHORT_LOAN", 7, 30, 1));
        service.saveProduct(product("INST_A", "INSTALLMENT", 180, 360, 12));

        BigDecimal same = service.productSimilarity("CASH_A", "CASH_A");
        BigDecimal related = service.productSimilarity("CASH_A", "SHORT_A");
        BigDecimal different = service.productSimilarity("CASH_A", "INST_A");
        BigDecimal unknown = service.productSimilarity("CASH_A", "NOT_EXISTS");
        BigDecimal symmetric = service.productSimilarity("SHORT_A", "CASH_A");

        assertAll(
            () -> assertEquals(0, BigDecimal.ONE.compareTo(same)),
            () -> assertTrue(related.compareTo(different) > 0),
            () -> assertTrue(related.compareTo(unknown) > 0),
            () -> assertEquals(0, unfamiliar(related).compareTo(symmetric)),
            () -> assertTrue(different.compareTo(BigDecimal.ZERO) > 0),
            () -> assertEquals(0, new BigDecimal("0.35").compareTo(unknown))
        );
    }

    @Test
    @DisplayName("批量导入机构与产品维度")
    void shouldImportDimensionsInBatch() {
        int imported = service.importInstitutions(List.of(
            institution("I1", "Institution 1", "HEAD", "BANK", "0.9"),
            institution("I2", "Institution 2", "TAIL", "FINTECH", "0.4")));

        assertEquals(2, imported);
        assertEquals(2, institutions.size());
        assertEquals("TAIL", service.institutionByCode("I2").getInstitutionLevel());
    }

    private BigDecimal unfamiliar(BigDecimal value) {
        return value;
    }

    private RiskListInstitutionDim institution(String code, String name, String level, String type,
                                              String credibility) {
        RiskListInstitutionDim dim = new RiskListInstitutionDim();
        dim.setInstitutionCode(code);
        dim.setInstitutionName(name);
        dim.setInstitutionLevel(level);
        dim.setInstitutionType(type);
        dim.setCountryCode("mx");
        dim.setCredibilityScore(new BigDecimal(credibility));
        return dim;
    }

    private RiskListProductDim product(String code, String type, int termMin, int termMax, int installments) {
        RiskListProductDim dim = new RiskListProductDim();
        dim.setProductCode(code);
        dim.setProductName(code);
        dim.setProductType(type);
        dim.setTermMin(termMin);
        dim.setTermMax(termMax);
        dim.setInstallmentCount(installments);
        return dim;
    }
}
