package com.folypay.credit.core.identity;

import java.time.Duration;

/** 身份证据受控对象存储边界，只生成短期URL，不读取或记录正文。 */
public interface IdentityEvidenceStorage {

    /** 为已验证归属和权限的oss://引用生成短期下载地址。 */
    String createTemporaryUrl(String resourceRef, Duration ttl);
}
