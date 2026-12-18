package com.folypay.mall.credit;

import com.folypay.credit.api.RemoteCreditService;
import com.folypay.credit.api.domain.RemoteLoanApplyBo;
import com.folypay.credit.api.domain.RemoteLoanApplyVo;
import com.folypay.credit.api.domain.apply.ApplyHeader;
import com.folypay.credit.api.domain.apply.ApplyInfo;
import com.folypay.credit.api.domain.apply.CustomerBasicInfo;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.mall.config.properties.MallInstallmentProperties;
import com.folypay.mall.domain.MallOrder;
import com.folypay.mall.domain.bo.AppOrderCreateBo;
import com.folypay.mall.domain.vo.MallGoodsVo;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.dubbo.config.annotation.DubboReference;
import org.springframework.stereotype.Service;

/**
 * 商城调用信贷服务的分期联动客户端。
 *
 * @author xiongdun
 * @since 2026/12/18
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class MallCreditService {

    private final MallInstallmentProperties installmentProperties;

    @DubboReference(check = false)
    private RemoteCreditService remoteCreditService;

    /**
     * 分期下单后发起授信进件, 返回授信申请编号
     */
    public String applyInstallmentCredit(MallOrder order, AppOrderCreateBo bo, MallGoodsVo goods) {
        RemoteApplyMessage message = new RemoteApplyMessage();

        ApplyHeader header = new ApplyHeader();
        header.setSeqNo(order.getOrderNo());
        header.setPartnerReqNo(order.getOrderNo());
        header.setChannel("MALL");
        message.setHeader(header);

        ApplyInfo applyInfo = new ApplyInfo();
        applyInfo.setProductId(requiredProductId());
        applyInfo.setApplyAmount(order.getInstallmentAmount());
        applyInfo.setCurrency(order.getCurrency());
        applyInfo.setApplyTerm(order.getInstallmentTerm());
        applyInfo.setPurpose("分期购买");
        applyInfo.setDownPayment(order.getDownPayment());
        applyInfo.setGoodsPrice(order.getTotalAmount());
        applyInfo.setGoodsId(goods != null ? goods.getGoodsId() : null);
        applyInfo.setGoodsName(goods != null ? goods.getNameEs() : null);
        applyInfo.setMallOrderNo(order.getOrderNo());
        message.setApplyInfo(applyInfo);

        CustomerBasicInfo customer = new CustomerBasicInfo();
        customer.setDocumentType(bo.getDocumentType());
        customer.setDocumentNumber(bo.getDocumentNumber());
        customer.setCustomerName(bo.getContactName());
        customer.setMobile(bo.getContactPhone());
        customer.setLang("es");
        message.setCustomerInfo(customer);

        RemoteApplyResult result = remoteCreditService.applyCredit(message);
        return result != null ? result.getApplyNo() : null;
    }

    private Long requiredProductId() {
        Long productId = installmentProperties.getProductId();
        if (productId == null || productId <= 0) {
            throw new ServiceException("未配置有效的分期授信产品ID: mall.installment.product-id");
        }
        return productId;
    }

    /**
     * 门店确认交付后发起用信, 返回借据编号(放款成功时)
     */
    public String applyInstallmentLoan(MallOrder order) {
        RemoteLoanApplyBo request = new RemoteLoanApplyBo();
        request.setCreditContractNo(order.getCreditContractNo());
        request.setMallOrderNo(order.getOrderNo());
        request.setLoanAmount(order.getInstallmentAmount());
        request.setTerm(order.getInstallmentTerm());
        RemoteLoanApplyVo result = remoteCreditService.applyLoan(request);
        return result != null ? result.getBillNo() : null;
    }

}
