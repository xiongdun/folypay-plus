package org.dromara.common.bus.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.time.Duration;

/**
 * Redis bus binder properties.
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@ConfigurationProperties(prefix = "spring.cloud.bus.redis")
public class RedisBusProperties {

    /**
     * Pending messages idle longer than this value can be claimed by another consumer.
     */
    private Duration claimIdleTimeout = Duration.ofSeconds(30);

    /**
     * Maximum pending messages to claim in one poll.
     */
    private int claimCount = 10;

    /**
     * Maximum new messages to read in one poll.
     */
    private int readCount = 10;

    /**
     * Blocking read timeout.
     */
    private Duration readTimeout = Duration.ofSeconds(2);

    /**
     * Maximum delivery attempts before sending to DLQ.
     */
    private int maxAttempts = 3;

    /**
     * Whether to write exhausted messages to a dead-letter stream.
     */
    private boolean dlqEnabled = true;

    /**
     * Maximum Redis Stream length. Redis applies this approximately.
     */
    private int streamMaxLen = 10000;

    /**
     * get claim idle timeout
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public Duration getClaimIdleTimeout() {
        return claimIdleTimeout;
    }

    /**
     * set claim idle timeout
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setClaimIdleTimeout(Duration claimIdleTimeout) {
        this.claimIdleTimeout = claimIdleTimeout;
    }

    /**
     * get claim count
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public int getClaimCount() {
        return claimCount;
    }

    /**
     * set claim count
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setClaimCount(int claimCount) {
        this.claimCount = claimCount;
    }

    /**
     * get read count
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public int getReadCount() {
        return readCount;
    }

    /**
     * set read count
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setReadCount(int readCount) {
        this.readCount = readCount;
    }

    /**
     * get read timeout
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public Duration getReadTimeout() {
        return readTimeout;
    }

    /**
     * set read timeout
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setReadTimeout(Duration readTimeout) {
        this.readTimeout = readTimeout;
    }

    /**
     * get max attempts
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public int getMaxAttempts() {
        return maxAttempts;
    }

    /**
     * set max attempts
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setMaxAttempts(int maxAttempts) {
        this.maxAttempts = maxAttempts;
    }

    /**
     * is dlq enabled
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public boolean isDlqEnabled() {
        return dlqEnabled;
    }

    /**
     * set dlq enabled
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setDlqEnabled(boolean dlqEnabled) {
        this.dlqEnabled = dlqEnabled;
    }

    /**
     * get stream max len
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public int getStreamMaxLen() {
        return streamMaxLen;
    }

    /**
     * set stream max len
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    public void setStreamMaxLen(int streamMaxLen) {
        this.streamMaxLen = streamMaxLen;
    }

}
