package com.folypay.mall.controller;

import cn.dev33.satoken.annotation.SaCheckLogin;
import com.folypay.common.core.domain.R;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.api.domain.RemoteCreditActionVo;
import com.folypay.credit.api.domain.RemoteCreditBehaviorReceiptVo;
import com.folypay.credit.api.domain.RemoteCreditDeviceReportResult;
import com.folypay.credit.api.domain.RemoteCreditGrantStateVo;
import com.folypay.credit.api.domain.RemoteCreditDraftVo;
import com.folypay.credit.api.domain.RemoteCreditVersionVo;
import com.folypay.mall.domain.bo.AppCreditBehaviorReportBo;
import com.folypay.mall.domain.bo.AppCreditDeviceReportBo;
import com.folypay.mall.domain.bo.AppInstallmentSubmitBo;
import com.folypay.mall.store.service.StoreWorkbenchModels;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditConfirmBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditRenewBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSignBo;
import com.folypay.mall.purchase.domain.bo.PurchaseCreditSelectBo;
import com.folypay.mall.purchase.service.PurchaseCreditJourneyService;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 线上线下流程中客户本人的版本化分期授信入口。 */
@Validated
@SaCheckLogin
@RequiredArgsConstructor
@RestController
@RequestMapping("/app/purchase-credit")
public class AppPurchaseCreditController extends BaseController {

    private final PurchaseCreditJourneyService creditJourneyService;

    @GetMapping("/{orderNo}/state")
    public R<RemoteCreditGrantStateVo> state(@PathVariable String orderNo) {
        return R.ok(creditJourneyService.state(orderNo));
    }

    @GetMapping("/{orderNo}/draft")
    public R<RemoteCreditDraftVo> draft(@PathVariable String orderNo) {
        return R.ok(creditJourneyService.getDraft(orderNo));
    }

    @PostMapping("/{orderNo}/draft")
    public R<RemoteCreditVersionVo> saveDraft(@PathVariable String orderNo,
                                              @Validated @RequestBody AppInstallmentSubmitBo bo) {
        return R.ok(creditJourneyService.saveDraft(orderNo, bo));
    }

    @PostMapping("/{orderNo}/submit")
    public R<RemoteCreditVersionVo> submit(@PathVariable String orderNo,
                                           @Validated @RequestBody AppInstallmentSubmitBo bo) {
        return R.ok(creditJourneyService.submit(orderNo, bo));
    }

    @PostMapping("/{orderNo}/device")
    public R<RemoteCreditDeviceReportResult> reportDevice(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @Validated @RequestBody AppCreditDeviceReportBo bo) {
        return R.ok(creditJourneyService.reportDevice(orderNo, bo));
    }

    @PostMapping("/{orderNo}/behavior/events")
    public R<RemoteCreditBehaviorReceiptVo> reportBehaviorEvents(
        @PathVariable @NotBlank @Size(max = 32) String orderNo,
        @Validated @RequestBody AppCreditBehaviorReportBo bo) {
        return R.ok(creditJourneyService.reportBehaviorEvents(orderNo, bo));
    }

    @PostMapping("/{orderNo}/offer/confirm")
    public R<RemoteCreditActionVo> confirm(@PathVariable String orderNo,
                                           @Validated @RequestBody PurchaseCreditConfirmBo bo) {
        return R.ok(creditJourneyService.confirmOffer(orderNo, bo));
    }

    @PostMapping("/{orderNo}/offer/select")
    public R<RemoteCreditActionVo> selectOffer(@PathVariable String orderNo,
                                               @Validated @RequestBody PurchaseCreditSelectBo bo) {
        return R.ok(creditJourneyService.selectOffer(orderNo, bo));
    }

    @PostMapping("/{orderNo}/offer/renew")
    public R<RemoteCreditActionVo> renew(@PathVariable String orderNo,
                                         @Validated @RequestBody PurchaseCreditRenewBo bo) {
        return R.ok(creditJourneyService.renewOffer(orderNo, bo));
    }

    @PostMapping("/{orderNo}/offer/sign")
    public R<RemoteCreditActionVo> sign(@PathVariable String orderNo,
                                        @Validated @RequestBody PurchaseCreditSignBo bo) {
        return R.ok(creditJourneyService.signOffer(orderNo, bo));
    }

    @GetMapping("/{orderNo}/vehicle-evidence")
    public R<StoreWorkbenchModels.VehicleEvidenceResponse> vehicleEvidence(@PathVariable String orderNo) {
        return R.ok(creditJourneyService.vehicleEvidence(orderNo));
    }

    @PutMapping("/{orderNo}/vehicle-evidence")
    public R<StoreWorkbenchModels.VehicleEvidenceResponse> saveVehicleEvidence(
        @PathVariable String orderNo,
        @RequestBody StoreWorkbenchModels.VehicleEvidenceRequest request) {
        return R.ok(creditJourneyService.saveVehicleEvidence(orderNo, request));
    }
}
