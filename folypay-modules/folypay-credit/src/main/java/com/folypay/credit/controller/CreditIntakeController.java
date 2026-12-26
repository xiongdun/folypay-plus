package com.folypay.credit.controller;

import lombok.RequiredArgsConstructor;
import com.folypay.common.core.domain.R;
import com.folypay.common.log.annotation.Log;
import com.folypay.common.log.enums.BusinessType;
import com.folypay.common.web.core.BaseController;
import com.folypay.credit.api.domain.apply.RemoteApplyMessage;
import com.folypay.credit.api.domain.apply.RemoteApplyResult;
import com.folypay.credit.api.domain.apply.DeviceInfo;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;
import com.folypay.credit.domain.CreditCustomerDevice;
import com.folypay.credit.domain.bo.CreditBehaviorEventBatchBo;
import com.folypay.credit.domain.vo.CreditBehaviorEventReceiptVo;
import com.folypay.credit.domain.vo.CreditDeviceViewVo;
import com.folypay.credit.service.ICreditBehaviorEventService;
import com.folypay.credit.service.ICreditBehaviorService;
import com.folypay.credit.service.ICreditDeviceSignalService;
import com.folypay.credit.service.ICreditIntakeService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Objects;

/**
 * 授信申请进件入口(REST, 经网关; 面向App/合作方, 非管理端)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
@Validated
@RequiredArgsConstructor
@RestController
@RequestMapping("/intake")
public class CreditIntakeController extends BaseController {

    private final ICreditIntakeService intakeService;
    private final ICreditBehaviorService behaviorService;

    @Autowired(required = false)
    private ICreditDeviceSignalService deviceSignalService;

    @Autowired(required = false)
    private ICreditBehaviorEventService behaviorEventService;

    /**
     * 授信申请进件受理
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Log(title = "授信进件", businessType = BusinessType.INSERT)
    @PostMapping("/apply")
    public R<RemoteApplyResult> apply(@Validated @RequestBody RemoteApplyMessage message) {
        return R.ok(intakeService.applyCredit(message));
    }

    /**
     * 设备指纹与环境信号接收(按申请编号关联，同申请同设备幂等更新，缺失标识记录缺失原因)
     *
     * @author xiongdun
     * @since 2026/12/26
     */
    @Log(title = "设备信号接收", businessType = BusinessType.INSERT)
    @PostMapping("/apply/{applyNo}/device")
    public R<CreditDeviceViewVo> receiveDevice(@PathVariable String applyNo, @RequestBody DeviceInfo device) {
        if (deviceSignalService == null) {
            throw new com.folypay.common.core.exception.ServiceException("设备指纹采集未开启");
        }
        CreditCustomerDevice saved = deviceSignalService.receive(applyNo, device);
        List<CreditDeviceViewVo> views = deviceSignalService.queryByApplyNo(applyNo);
        CreditDeviceViewVo view = views == null ? null : views.stream()
            .filter(item -> Objects.equals(item.getDeviceRecordId(), saved.getId()))
            .findFirst().orElse(null);
        return R.ok(view);
    }

    /**
     * 结构化申请行为事件上报(批次与事件编号幂等，授权校验，服务端接收时间，属性脱敏)
     *
     * @author xiongdun
     * @since 2026/12/26
     */
    @Log(title = "申请行为事件上报", businessType = BusinessType.INSERT, isSaveRequestData = false)
    @PostMapping("/apply/{applyNo}/behavior/events")
    public R<CreditBehaviorEventReceiptVo> uploadBehaviorEvents(@PathVariable String applyNo,
                                                                @Validated @RequestBody CreditBehaviorEventBatchBo batch) {
        if (behaviorEventService == null) {
            throw new com.folypay.common.core.exception.ServiceException("行为事件采集未开启");
        }
        return R.ok(behaviorEventService.ingest(applyNo, batch));
    }

    /**
     * 行为数据上传(通讯录/已装应用/位置轨迹/通话记录, 按申请编号关联, 独立于进件报文)
     *
     * @author xiongdun
     * @since 2026/12/13
     */
    @Log(title = "行为数据上传", businessType = BusinessType.INSERT)
    @PostMapping(value = "/apply/{applyNo}/behavior", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public R<RemoteBehaviorUploadResult> uploadBehavior(@PathVariable String applyNo,
                                                        @RequestParam String behaviorType,
                                                        @RequestParam Long consentId,
                                                        @RequestParam("file") MultipartFile file) throws IOException {
        RemoteBehaviorUpload request = new RemoteBehaviorUpload();
        request.setApplyNo(applyNo);
        request.setBehaviorType(behaviorType);
        request.setConsentId(consentId);
        request.setFileName(file.getOriginalFilename());
        request.setData(file.getBytes());
        return R.ok(behaviorService.upload(request));
    }

}
