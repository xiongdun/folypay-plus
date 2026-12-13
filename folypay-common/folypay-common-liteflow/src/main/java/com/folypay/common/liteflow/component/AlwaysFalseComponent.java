package com.folypay.common.liteflow.component;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeBooleanComponent;

/**
 * LiteFlow 恒为 false 的条件节点。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("alwaysFalse")
public class AlwaysFalseComponent extends NodeBooleanComponent {

    /**
     * process boolean
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean processBoolean() {
        return false;
    }

}
