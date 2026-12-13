package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * OCR识别INE/CURP证件并提取信息比对(模拟)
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
        context.getVariables().put("ocrPassed", true);
    }

}
