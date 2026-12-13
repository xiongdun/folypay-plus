package org.dromara.credit.service.impl;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.dromara.credit.api.domain.apply.CustomerBasicInfo;
import org.dromara.credit.domain.CustomerInfo;
import org.dromara.credit.mapper.CustomerInfoMapper;
import org.dromara.credit.service.ICustomerInfoService;
import org.springframework.stereotype.Service;

/**
 * 自然人客户主档 服务层实现
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@RequiredArgsConstructor
@Service
public class CustomerInfoServiceImpl extends ServiceImpl<CustomerInfoMapper, CustomerInfo> implements ICustomerInfoService {

    private final CustomerInfoMapper customerInfoMapper;

    /**
     * 按证件号码复用或建档: 已存在则复用其customerId, 不存在则新建主档
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public CustomerInfo reuseOrCreate(CustomerBasicInfo basic) {
        CustomerInfo existing = getByDocumentNumber(basic.getDocumentNumber());
        if (existing != null) {
            return existing;
        }
        CustomerInfo info = new CustomerInfo();
        info.setCustomerId(IdWorker.getId());
        info.setDocumentType(basic.getDocumentType());
        info.setDocumentNumber(basic.getDocumentNumber());
        info.setCustomerName(basic.getCustomerName());
        info.setCurp(basic.getCurp());
        info.setRfc(basic.getRfc());
        info.setIne(basic.getIne());
        info.setGender(basic.getGender());
        info.setBirthday(basic.getBirthday() != null ? basic.getBirthday().atStartOfDay() : null);
        info.setNationality(basic.getNationality());
        info.setBirthState(basic.getBirthState());
        info.setMaritalStatus(basic.getMaritalStatus());
        info.setDependents(basic.getDependents());
        info.setEducationLevel(basic.getEducationLevel());
        info.setMobile(basic.getMobile());
        info.setEmail(basic.getEmail());
        info.setLang(basic.getLang());
        customerInfoMapper.insert(info);
        return info;
    }

    /**
     * 按证件号码查询自然人主档
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Override
    public CustomerInfo getByDocumentNumber(String documentNumber) {
        return customerInfoMapper.lambda()
            .eq(CustomerInfo::getDocumentNumber, documentNumber)
            .one();
    }

}
