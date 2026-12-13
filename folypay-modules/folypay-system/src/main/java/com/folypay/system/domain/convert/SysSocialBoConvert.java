package com.folypay.system.domain.convert;

import io.github.linpeilie.BaseMapper;
import com.folypay.system.api.domain.bo.RemoteSocialBo;
import com.folypay.system.domain.bo.SysSocialBo;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;
import org.mapstruct.ReportingPolicy;

/**
 * 社交数据转换器
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Mapper(componentModel = MappingConstants.ComponentModel.SPRING, unmappedTargetPolicy = ReportingPolicy.IGNORE)
public interface SysSocialBoConvert extends BaseMapper<RemoteSocialBo, SysSocialBo> {
}
