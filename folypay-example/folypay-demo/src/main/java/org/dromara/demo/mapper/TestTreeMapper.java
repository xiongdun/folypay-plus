package org.dromara.demo.mapper;

import org.dromara.common.mybatis.annotation.DataColumn;
import org.dromara.common.mybatis.annotation.DataPermission;
import org.dromara.common.mybatis.core.mapper.BaseMapperPlus;
import org.dromara.demo.domain.TestTree;
import org.dromara.demo.domain.vo.TestTreeVo;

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
