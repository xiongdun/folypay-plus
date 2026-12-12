package org.dromara.resource.domain.vo;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.List;

/**
 * 消息盒子视图对象
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Data
public class SysMessageBoxVo implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private List<SysMessageVo> systemList = new ArrayList<>();

    private List<SysMessageVo> noticeList = new ArrayList<>();

    private List<SysMessageVo> workflowList = new ArrayList<>();
}
