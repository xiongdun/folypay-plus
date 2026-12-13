package com.folypay.common.mqtt.listener;

import lombok.extern.slf4j.Slf4j;
import net.dreamlu.mica.net.core.ChannelContext;
import org.dromara.mica.mqtt.core.client.IMqttClientConnectListener;
import org.dromara.mica.mqtt.core.client.MqttClientCreator;

/**
 * 客户端连接状态监听
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
public class MqttClientConnectListener implements IMqttClientConnectListener {
    //
    private final MqttClientCreator mqttClientCreator;

    /**
     * mqtt client connect listener
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public MqttClientConnectListener(MqttClientCreator mqttClientCreator) {
        this.mqttClientCreator = mqttClientCreator;
    }

    /**
     * on connected
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void onConnected(ChannelContext context, boolean isReconnect) {
        // 创建连接
        log.info("MqttConnectedEvent:{}", context);
    }

    /**
     * on disconnect
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void onDisconnect(ChannelContext context, Throwable throwable, String remark, boolean isRemove) {
        // 离线时更新重连
        log.info("MqttDisconnectEvent:{}", context, throwable);
        // 在断线时更新 clientId、username、password
//        mqttClientCreator.clientId("newClient" + System.currentTimeMillis())
//            .username("newUserName")
//            .password("newPassword");
    }
}
