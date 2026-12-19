package com.folypay.credit.liteflow.credit;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;

/**
 * 旧反欺诈占位节点；名单、反欺诈与风险结论统一由risk生成
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("antiFraud")
public class AntiFraudComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        throw new com.folypay.common.core.exception.ServiceException("反欺诈已收敛至risk,禁止credit本地默认通过");
    }

}
