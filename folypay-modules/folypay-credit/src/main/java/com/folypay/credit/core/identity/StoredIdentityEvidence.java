package com.folypay.credit.core.identity;

/** 供应商证据加密保存后的受控引用与哈希，不包含正文。 */
public record StoredIdentityEvidence(String resourceRef, String sha256) {
}
