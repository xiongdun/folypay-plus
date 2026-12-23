package com.folypay.credit.admin.mapper;

import com.folypay.common.mybatis.annotation.DataColumn;
import com.folypay.common.mybatis.annotation.DataPermission;
import com.folypay.credit.admin.domain.bo.CreditCollectionQueueQueryBo;
import com.folypay.credit.admin.domain.vo.CreditCollectionQueueItemVo;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

/**
 * 催收工作队列分页聚合：数据库分组/关联后分页，不逐借据查询或逐条 Dubbo。
 */
public interface CreditCollectionAdminMapper {

    @DataPermission({
        @DataColumn(key = "deptName", value = "lc.create_dept"),
        @DataColumn(key = "userName", value = "lc.create_by")
    })
    @Select("""
        <script>
        select lc.loan_contract_id as loanContractId, lc.bill_no as billNo,
               lc.customer_id as customerId, lc.principal as principal, lc.currency as currency,
               lc.biz_status as loanStatus,
               os.overdue_schedule_count as overdueScheduleCount,
               os.earliest_due_date as earliestDueDate,
               os.overdue_amount as overdueAmount,
               c.status as caseStatus, c.owner_id as ownerId, c.owner_name as ownerName,
               c.assigned_time as assignedTime, c.next_follow_time as nextFollowTime,
               c.version as caseVersion,
               cr.promise_date as latestPromiseDate, cr.next_follow_time as lastFollowTime,
               cr.create_time as lastCollectionTime
        from loan_contract lc
        join (
            select loan_contract_id, count(*) as overdue_schedule_count,
                   min(due_date) as earliest_due_date,
                   sum(coalesce(remain_amount, 0)) as overdue_amount
            from repay_schedule
            where biz_status = 'OVERDUE'
            group by loan_contract_id
        ) os on os.loan_contract_id = lc.loan_contract_id
        left join credit_admin_collection_case c on c.loan_contract_id = lc.loan_contract_id
        left join collection_record cr on cr.record_id = (
            select cr2.record_id from collection_record cr2
            where cr2.loan_contract_id = lc.loan_contract_id
            order by cr2.create_time desc, cr2.record_id desc limit 1
        )
        where 1 = 1
        <if test="bo.loanContractId != null"> and lc.loan_contract_id = #{bo.loanContractId}</if>
        <if test="bo.customerId != null"> and lc.customer_id = #{bo.customerId}</if>
        <if test="bo.billNo != null and bo.billNo != ''"> and lc.bill_no = #{bo.billNo}</if>
        <if test="bo.ownerId != null and bo.ownerId != ''"> and c.owner_id = #{bo.ownerId}</if>
        <if test="bo.caseStatus != null and bo.caseStatus != ''">
            <choose>
                <when test="bo.caseStatus == 'UNASSIGNED'"> and c.owner_id is null</when>
                <otherwise> and c.status = #{bo.caseStatus}</otherwise>
            </choose>
        </if>
        order by
        <choose>
            <when test="bo.sortField == 'overdueAmount'">os.overdue_amount desc, os.earliest_due_date asc,</when>
            <when test="bo.sortField == 'nextFollowTime'">coalesce(c.next_follow_time, cr.next_follow_time) asc, os.earliest_due_date asc,</when>
            <when test="bo.sortField == 'promiseDate'">cr.promise_date asc, os.earliest_due_date asc,</when>
            <otherwise>os.earliest_due_date asc,</otherwise>
        </choose>
        lc.loan_contract_id asc
        limit #{limit} offset #{offset}
        </script>
        """)
    List<CreditCollectionQueueItemVo> selectQueue(@Param("bo") CreditCollectionQueueQueryBo bo,
                                                  @Param("offset") long offset,
                                                  @Param("limit") int limit);

    @DataPermission({
        @DataColumn(key = "deptName", value = "lc.create_dept"),
        @DataColumn(key = "userName", value = "lc.create_by")
    })
    @Select("""
        <script>
        select count(*)
        from loan_contract lc
        join (
            select loan_contract_id
            from repay_schedule
            where biz_status = 'OVERDUE'
            group by loan_contract_id
        ) os on os.loan_contract_id = lc.loan_contract_id
        left join credit_admin_collection_case c on c.loan_contract_id = lc.loan_contract_id
        where 1 = 1
        <if test="bo.loanContractId != null"> and lc.loan_contract_id = #{bo.loanContractId}</if>
        <if test="bo.customerId != null"> and lc.customer_id = #{bo.customerId}</if>
        <if test="bo.billNo != null and bo.billNo != ''"> and lc.bill_no = #{bo.billNo}</if>
        <if test="bo.ownerId != null and bo.ownerId != ''"> and c.owner_id = #{bo.ownerId}</if>
        <if test="bo.caseStatus != null and bo.caseStatus != ''">
            <choose>
                <when test="bo.caseStatus == 'UNASSIGNED'"> and c.owner_id is null</when>
                <otherwise> and c.status = #{bo.caseStatus}</otherwise>
            </choose>
        </if>
        </script>
        """)
    long countQueue(@Param("bo") CreditCollectionQueueQueryBo bo);
}
