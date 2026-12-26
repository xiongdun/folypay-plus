package com.folypay.credit.mapper;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.common.mybatis.core.mapper.BaseMapperPlus;
import com.folypay.credit.domain.CollectionRecord;
import com.folypay.credit.domain.vo.CollectionRecordVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 催收记录 数据层
 *
 * @author xiongdun
 * @since 2026/12/12
 */
public interface CollectionRecordMapper extends BaseMapperPlus<CollectionRecord, CollectionRecordVo> {

    @Select("select * from collection_record where receipt_no = #{receiptNo} and del_flag = '0' limit 1")
    CollectionRecord selectByReceiptNo(@Param("receiptNo") String receiptNo);

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default Page<CollectionRecordVo> selectAdminPage(Page<CollectionRecord> page, Wrapper<CollectionRecord> wrapper) {
        return this.selectVoPage(page, wrapper);
    }

    @DataPermission({
        @DataColumn(key = "deptName", value = "create_dept"),
        @DataColumn(key = "userName", value = "create_by")
    })
    default List<CollectionRecordVo> selectAdminList(Wrapper<CollectionRecord> wrapper) {
        return this.selectVoList(wrapper);
    }
}
