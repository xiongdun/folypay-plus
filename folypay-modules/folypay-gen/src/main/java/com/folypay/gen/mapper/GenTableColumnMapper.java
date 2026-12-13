package com.folypay.gen.mapper;

import com.baomidou.mybatisplus.annotation.InterceptorIgnore;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.gen.domain.GenTableColumn;

/**
 * 业务字段 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@InterceptorIgnore(dataPermission = "true", tenantLine = "true")
public interface GenTableColumnMapper extends BaseMapperPlus<GenTableColumn, GenTableColumn> {

}
