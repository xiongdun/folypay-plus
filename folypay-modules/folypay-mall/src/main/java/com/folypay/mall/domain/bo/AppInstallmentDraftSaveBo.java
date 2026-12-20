package com.folypay.mall.domain.bo;

import com.folypay.common.core.validate.AddGroup;
import com.folypay.common.core.validate.EditGroup;
import com.folypay.mall.domain.MallInstallmentDraft;
import io.github.linpeilie.annotations.AutoMapper;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

/**
 * 客户分步草稿保存请求
 *
 * @author xiongdun
 * @since 2026/12/19
 */
@Data
@AutoMapper(target = MallInstallmentDraft.class, reverseConvertGenerate = false)
public class AppInstallmentDraftSaveBo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    /** 分步JSON内容;空字符串不会覆盖已有非空内容 */
    @NotNull(message = "草稿内容不能为空", groups = {AddGroup.class, EditGroup.class})
    @Size(max = 65535, message = "草稿内容过长", groups = {AddGroup.class, EditGroup.class})
    private String content;

    /** 当前版本;首次保存为0,更新必须携带读取到的版本 */
    @NotNull(message = "草稿版本不能为空", groups = {AddGroup.class, EditGroup.class})
    @Min(value = 0, message = "草稿版本不合法", groups = {AddGroup.class, EditGroup.class})
    private Integer version;
}
