package org.dromara.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.credit.liteflow.CreditFlowContext;

/**
 * OCR识别INE/CURP证件并提取信息比对(模拟)
 *
 * @author folypay
 */
@LiteflowComponent("ocr")
public class OcrComponent extends NodeComponent {

    @Override
    public void process() {
        CreditFlowContext context = getContextBean(CreditFlowContext.class);
        context.getVariables().put("ocrPassed", true);
    }

}
