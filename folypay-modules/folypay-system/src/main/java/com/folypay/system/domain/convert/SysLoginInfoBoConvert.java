package com.folypay.system.domain.convert;

import io.github.linpeilie.BaseMapper;
import com.folypay.system.api.domain.bo.RemoteLoginInfoBo;
import com.folypay.system.domain.bo.SysLoginInfoBo;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 登录日志转换器
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysLoginInfoBoConvert extends BaseMapper<RemoteLoginInfoBo, SysLoginInfoBo> {

}
