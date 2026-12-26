package com.folypay.credit.mapper;

import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CreditIdentityVerification;
import com.folypay.credit.domain.vo.CreditIdentityVerificationVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;

/** 身份验证请求数据层。 */
public interface CreditIdentityVerificationMapper extends BaseMapperPlus<CreditIdentityVerification, CreditIdentityVerificationVo> {

    /** 统计时间窗内指定申请和类型的风险加验尝试次数。 */
    @Select("select count(1) from credit_identity_verification "
        + "where apply_id = #{applyId} and verification_type = #{verificationType} "
        + "and step_up_id is not null and create_time >= #{fromTime}")
    long countStepUpAttempts(@Param("applyId") Long applyId, @Param("verificationType") String verificationType,
                             @Param("fromTime") LocalDateTime fromTime);

    /** 查询指定申请和类型最近一次风险加验尝试，用于冷却判断。 */
    @Select("select * from credit_identity_verification "
        + "where apply_id = #{applyId} and verification_type = #{verificationType} "
        + "and step_up_id is not null order by create_time desc, verification_id desc limit 1")
    CreditIdentityVerification selectLatestStepUpAttempt(@Param("applyId") Long applyId,
                                                          @Param("verificationType") String verificationType);
}
