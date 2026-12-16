package com.folypay.credit.service;

import com.folypay.credit.api.domain.apply.RemoteBehaviorUpload;
import com.folypay.credit.api.domain.apply.RemoteBehaviorUploadResult;

/**
 * 行为数据上传 服务层(通讯录/已装应用/位置轨迹/通话记录)
 *
 * @author xiongdun
 * @since 2026/12/13
 */
public interface ICreditBehaviorService {

    /**
     * 上传行为数据: 校验申请与采集开关、校验授权、整份数据加密后写入对象存储、保存摘要与哈希索引
     *
     * @param request 上传请求
     * @return 上传结果(只含摘要)
     */
    RemoteBehaviorUploadResult upload(RemoteBehaviorUpload request);

}
