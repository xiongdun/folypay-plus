package org.dromara.stream.listener;

import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionListener;
import org.apache.rocketmq.spring.core.RocketMQLocalTransactionState;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;
import org.dromara.common.core.utils.StringUtils;

/**
 * @author xiongdun
 * @since 2026/12/12
 **/
/**
 * TranscationRocketListener 类
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@Component
@RocketMQTransactionListener
public class TranscationRocketListener implements RocketMQLocalTransactionListener {

    /**
     * execute local transaction
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RocketMQLocalTransactionState executeLocalTransaction(Message message, Object o) {
        log.info("执行本地事务");
        String tag = String.valueOf(message.getHeaders().get("rocketmq_TAGS"));
        if (StringUtils.equals("TAG-1", tag)) {
            //这里只讲TAGA消息提交，状态为可执行
            log.info("【监听器】这里是校验TAG-1;提交状态:COMMIT");
            return RocketMQLocalTransactionState.COMMIT;
        } else if (StringUtils.equals("TAG-2", tag)) {
            log.info("【监听器】这里是校验TAG-2;提交状态:ROLLBACK");
            return RocketMQLocalTransactionState.ROLLBACK;
        } else if (StringUtils.equals("TAG-3", tag)) {
            log.info("【监听器】这里是校验TAG-3;提交状态:UNKNOWN");
            return RocketMQLocalTransactionState.UNKNOWN;
        }
        log.info("=========【监听器】提交状态:UNKNOWN");
        return RocketMQLocalTransactionState.UNKNOWN;
    }

    /**
     * check local transaction
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public RocketMQLocalTransactionState checkLocalTransaction(Message message) {
        log.info("【监听器】检查本地交易===>{}", message);
        return RocketMQLocalTransactionState.COMMIT;
    }

}
