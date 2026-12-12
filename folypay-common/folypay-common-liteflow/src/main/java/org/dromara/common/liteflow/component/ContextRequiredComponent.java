package org.dromara.common.liteflow.component;

import com.yomahub.liteflow.annotation.LiteflowComponent;
import com.yomahub.liteflow.core.NodeComponent;
import org.dromara.common.core.exception.ServiceException;

/**
 * LiteFlow 上下文必填校验节点。
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@LiteflowComponent("contextRequired")
public class ContextRequiredComponent extends NodeComponent {

    /**
     * process
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void process() {
        if (getFirstContextBean() == null) {
            throw new ServiceException("LiteFlow 上下文不能为空");
        }
    }

}
