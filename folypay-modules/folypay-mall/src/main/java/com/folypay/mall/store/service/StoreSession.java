package com.folypay.mall.store.service;

import java.util.Set;

/** 当前请求的员工、门店和客户端权限上下文。 */
public record StoreSession(Long employeeId, Long storeId, Set<String> permissions) {
}
