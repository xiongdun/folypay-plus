package com.folypay.demo.mapper;

import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.demo.domain.TestTree;
import com.folypay.demo.domain.vo.TestTreeVo;

/**
 * 测试树表Mapper接口
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@DataPermission({
    @DataColumn(key = "deptName", value = "dept_id"),
    @DataColumn(key = "userName", value = "user_id")
})
/**
 * TestTreeMapper 接口
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface TestTreeMapper extends BaseMapperPlus<TestTree, TestTreeVo> {

}
