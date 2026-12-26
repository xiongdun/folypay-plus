package com.folypay.credit.service;

import java.time.LocalDateTime;

/**
 * 通讯录、已装应用、位置轨迹与通话记录加密文件的安全解析服务。
 *
 * @author xiongdun
 * @since 2026/12/26
 */
public interface ICreditBehaviorParseService {

    /**
     * 解析单条行为文件并写入聚合摘要与哈希特征，已解析记录直接返回既有摘要。
     *
     * @param behaviorId 行为数据摘要ID
     * @return 聚合摘要 JSON；已过期清理的记录返回 null
     */
    String parse(Long behaviorId);

    /**
     * 批量解析待处理行为文件。
     *
     * @param limit 单批最大条数
     * @return 成功解析条数
     */
    int parsePending(int limit);

    /**
     * 清理超过保留期的行为文件与记录。
     *
     * @param now 当前时间
     * @return 清理条数
     */
    int cleanupExpired(LocalDateTime now);
}
