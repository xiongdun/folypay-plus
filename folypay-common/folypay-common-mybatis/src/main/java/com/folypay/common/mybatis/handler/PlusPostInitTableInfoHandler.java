package com.folypay.common.mybatis.handler;

import cn.hutool.core.convert.Convert;
import com.baomidou.mybatisplus.core.handlers.PostInitTableInfoHandler;
import com.baomidou.mybatisplus.core.metadata.TableInfo;
import org.apache.ibatis.session.Configuration;
import com.folypay.common.core.utils.SpringUtils;
import com.folypay.common.core.utils.reflect.ReflectUtils;

/**
 * 修改表信息初始化方式
 * 目前用于全局修改是否使用逻辑删除
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public class PlusPostInitTableInfoHandler implements PostInitTableInfoHandler {

    /**
     * post table info
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public TableInfo postTableInfo(TableInfo tableInfo, Configuration configuration) {
        String flag = SpringUtils.getProperty("mybatis-plus.enableLogicDelete", "true");
        // 只有关闭时 统一设置false 为true时mp自动判断不处理
        if (!Convert.toBool(flag)) {
            ReflectUtils.setFieldValue(tableInfo, "withLogicDelete", false);
        }
        return tableInfo;
    }

}
