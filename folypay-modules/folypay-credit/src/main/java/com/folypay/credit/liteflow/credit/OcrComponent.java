package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import com.folypay.credit.liteflow.CreditFlowContext;

/**
 * 固定进件 OCR 结果快照数量，不在 credit 伪造识别通过结论
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("ocr")
public class OcrComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        Object documentCount = context.getVariables().get("documentCount");
        context.getVariables().put("ocrSnapshotCount", documentCount instanceof Number ? documentCount : 0);
    }

}
