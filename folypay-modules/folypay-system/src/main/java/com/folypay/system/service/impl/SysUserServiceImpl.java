package com.folypay.system.service.impl;

import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.convert.Convert;
import cn.hutool.core.util.ArrayUtil;
import cn.hutool.core.util.ObjectUtil;
import com.baomidou.lock.LockInfo;
import com.baomidou.lock.LockTemplate;
import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import com.folypay.common.core.constant.CacheNames;
import com.folypay.common.core.constant.SystemConstants;
import com.folypay.common.core.domain.PageResult;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.utils.*;
import com.folypay.common.mybatis.core.page.PageQuery;
import com.folypay.common.mybatis.core.query.QueryBuilder;
import com.folypay.common.satoken.utils.LoginHelper;
import com.folypay.system.domain.SysUser;
import com.folypay.system.domain.SysUserPost;
import com.folypay.system.domain.SysUserRole;
import com.folypay.system.domain.bo.SysUserBo;
import com.folypay.system.domain.vo.SysPostVo;
import com.folypay.system.domain.vo.SysRoleVo;
import com.folypay.system.domain.vo.SysUserExportVo;
import com.folypay.system.domain.vo.SysUserVo;
import com.folypay.system.mapper.*;
import com.folypay.system.service.ISysUserService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.*;
import java.util.function.Supplier;

/**
 * 用户 业务层处理
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@Slf4j
@RequiredArgsConstructor
@Service
public class SysUserServiceImpl extends ServiceImpl<SysUserMapper, SysUser> implements ISysUserService {

    private final SysUserMapper userMapper;
    private final SysDeptMapper deptMapper;
    private final SysRoleMapper roleMapper;
    private final SysPostMapper postMapper;
    private final SysUserRoleMapper userRoleMapper;
    private final SysUserPostMapper userPostMapper;

    @Autowired(required = false)
    private LockTemplate lockTemplate;

    @Autowired(required = false)
    private PlatformTransactionManager transactionManager;

    /**
     * select page user list
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<SysUserVo> selectPageUserList(SysUserBo user, PageQuery pageQuery) {
        Page<SysUserVo> page = userMapper.selectPageUserList(pageQuery.build(), this.buildQueryWrapper(user));
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 根据条件分页查询用户列表
     *
     * @param user 用户信息
     * @return 用户信息集合信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysUserExportVo> selectUserExportList(SysUserBo user) {
        List<Long> deptIds = ObjectUtil.isNotNull(user.getDeptId()) ? deptMapper.selectDeptAndChildById(user.getDeptId()) : null;
        return userMapper.selectUserExportList(user, deptIds);
    }

    private Wrapper<SysUser> buildQueryWrapper(SysUserBo user) {
        Map<String, Object> params = user.getParams();
        LambdaQueryWrapper<SysUser> wrapper = QueryBuilder.lambda(SysUser.class)
            .eqIfPresent(SysUser::getUserId, user.getUserId())
            .in(StringUtils.isNotBlank(user.getUserIds()), SysUser::getUserId, StringUtils.splitTo(user.getUserIds(), Convert::toLong))
            .likeIfText(SysUser::getUserName, user.getUserName())
            .likeIfText(SysUser::getNickName, user.getNickName())
            .eqIfText(SysUser::getStatus, user.getStatus())
            .likeIfText(SysUser::getPhoneNumber, user.getPhoneNumber())
            .betweenParams(SysUser::getCreateTime, params, "beginTime", "endTime")
            .and(ObjectUtil.isNotNull(user.getDeptId()), w -> {
                List<Long> ids = deptMapper.selectDeptAndChildById(user.getDeptId());
                w.in(SysUser::getDeptId, ids);
            })
            .orderByAsc(SysUser::getUserId)
            .build();
        if (StringUtils.isNotBlank(user.getExcludeUserIds())) {
            wrapper.notIn(SysUser::getUserId, StringUtils.splitTo(user.getExcludeUserIds(), Convert::toLong));
        }
        return wrapper;
    }

    /**
     * 根据条件分页查询已分配用户角色列表
     *
     * @param user 用户信息
     * @return 用户信息集合信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<SysUserVo> selectAllocatedList(SysUserBo user, PageQuery pageQuery) {
        Page<SysUserVo> page = userMapper.selectAllocatedList(pageQuery.build(), user);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 根据条件分页查询未分配用户角色列表
     *
     * @param user 用户信息
     * @return 用户信息集合信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public PageResult<SysUserVo> selectUnallocatedList(SysUserBo user, PageQuery pageQuery) {
        List<Long> userIds = userRoleMapper.selectUserIdsByRoleId(user.getRoleId());
        Page<SysUserVo> page = userMapper.selectUnallocatedList(pageQuery.build(), user, userIds);
        return PageResult.build(page.getRecords(), page.getTotal());
    }

    /**
     * 通过用户名查询用户
     *
     * @param userName 用户名
     * @return 用户对象信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public SysUserVo selectUserByUserName(String userName) {
        return userMapper.lambda().eq(SysUser::getUserName, userName).voOne();
    }

    /**
     * 通过手机号查询用户
     *
     * @param phoneNumber 手机号
     * @return 用户对象信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public SysUserVo selectUserByPhoneNumber(String phoneNumber) {
        if (StringUtils.isBlank(phoneNumber)) {
            return null;
        }
        List<SysUserVo> users = userMapper.lambda()
            .in(SysUser::getPhoneNumber, PhoneNumberUtils.lookupCandidates(phoneNumber))
            .voList();
        return users.size() == 1 ? users.get(0) : null;
    }

    /**
     * 通过用户ID查询用户
     *
     * @param userId 用户ID
     * @return 用户对象信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public SysUserVo selectUserById(Long userId) {
        SysUserVo user = userMapper.selectVoById(userId);
        if (ObjectUtil.isNull(user)) {
            return user;
        }
        user.setRoles(roleMapper.selectRolesByUserId(user.getUserId()));
        return user;
    }

    /**
     * 通过用户ID串查询用户
     *
     * @param userIds 用户ID串
     * @param deptId  部门id
     * @return 用户列表信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysUserVo> selectUserByIds(List<Long> userIds, Long deptId) {
        return userMapper.selectUserList(userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getUserName, SysUser::getNickName, SysUser::getEmail, SysUser::getPhoneNumber)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .eqIfPresent(SysUser::getDeptId, deptId)
            .inIfNotEmpty(SysUser::getUserId, userIds)
            .build());
    }

    /**
     * 查询用户所属角色组
     *
     * @param userId 用户ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectUserRoleGroup(Long userId) {
        List<SysRoleVo> list = roleMapper.selectRolesByUserId(userId);
        if (CollUtil.isEmpty(list)) {
            return StringUtils.EMPTY;
        }
        return StreamUtils.join(list, SysRoleVo::getRoleName);
    }

    /**
     * 查询用户所属岗位组
     *
     * @param userId 用户ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectUserPostGroup(Long userId) {
        List<SysPostVo> list = postMapper.selectPostsByUserId(userId);
        if (CollUtil.isEmpty(list)) {
            return StringUtils.EMPTY;
        }
        return StreamUtils.join(list, SysPostVo::getPostName);
    }

    /**
     * 校验用户账号是否唯一
     *
     * @param user 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkUserNameUnique(SysUserBo user) {
        boolean exist = userMapper.lambda()
            .eq(SysUser::getUserName, user.getUserName())
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    /**
     * 校验手机号码是否唯一
     *
     * @param user 用户信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkPhoneUnique(SysUserBo user) {
        if (StringUtils.isBlank(user.getPhoneNumber())) {
            return true;
        }
        boolean exist = userMapper.lambda()
            .in(SysUser::getPhoneNumber, PhoneNumberUtils.lookupCandidates(user.getPhoneNumber()))
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    /**
     * 校验email是否唯一
     *
     * @param user 用户信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean checkEmailUnique(SysUserBo user) {
        boolean exist = userMapper.lambda()
            .eq(SysUser::getEmail, user.getEmail())
            .neIfPresent(SysUser::getUserId, user.getUserId())
            .exists();
        return !exist;
    }

    /**
     * 校验用户是否允许操作
     *
     * @param userId 用户ID
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void checkUserAllowed(Long userId) {
        if (ObjectUtil.isNotNull(userId) && LoginHelper.isSuperAdmin(userId)) {
            throw new ServiceException("不允许操作超级管理员用户");
        }
    }

    /**
     * 校验用户是否有数据权限
     *
     * @param userId 用户id
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void checkUserDataScope(Long userId) {
        if (ObjectUtil.isNull(userId)) {
            return;
        }
        if (LoginHelper.isSuperAdmin()) {
            return;
        }
        if (userMapper.countUserById(userId) == 0) {
            throw new ServiceException("没有权限访问用户数据！");
        }
    }

    /**
     * 新增保存用户信息
     *
     * @param user 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int insertUser(SysUserBo user) {
        normalizePhoneOrThrow(user);
        return withPhoneLock(user.getPhoneNumber(), () -> inTransaction(() -> {
            ensurePhoneAvailable(user);
            SysUser sysUser = MapstructUtils.convert(user, SysUser.class);
            // 新增用户信息
            int rows = userMapper.insert(sysUser);
            user.setUserId(sysUser.getUserId());
            // 新增用户岗位关联
            insertUserPost(user, false);
            // 新增用户与角色管理
            insertUserRole(user, false);
            return rows;
        }));
    }

    /**
     * 注册用户信息
     *
     * @param user 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public boolean registerUser(SysUserBo user) {
        normalizePhoneOrThrow(user);
        return withPhoneLock(user.getPhoneNumber(), () -> {
            ensurePhoneAvailable(user);
            user.setCreateBy(0L);
            user.setUpdateBy(0L);
            SysUser sysUser = MapstructUtils.convert(user, SysUser.class);
            return userMapper.insert(sysUser) > 0;
        });
    }

    /**
     * 修改保存用户信息
     *
     * @param user 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @CacheEvict(cacheNames = CacheNames.SYS_NICKNAME, key = "#user.userId")
    public int updateUser(SysUserBo user) {
        normalizePhoneOrThrow(user);
        return withPhoneLock(user.getPhoneNumber(), () -> inTransaction(() -> {
            ensurePhoneAvailable(user);
            // 新增用户与角色管理
            insertUserRole(user, true);
            // 新增用户与岗位管理
            insertUserPost(user, true);
            SysUser sysUser = MapstructUtils.convert(user, SysUser.class);
            // 防止错误更新后导致的数据误删除
            int flag = userMapper.updateById(sysUser);
            if (flag < 1) {
                throw new ServiceException("修改用户{}信息失败", user.getUserName());
            }
            return flag;
        }));
    }

    /**
     * 用户授权角色
     *
     * @param userId  用户ID
     * @param roleIds 角色组
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void insertUserAuth(Long userId, Long[] roleIds) {
        insertUserRole(userId, roleIds, true);
    }

    /**
     * 修改用户状态
     *
     * @param userId 用户ID
     * @param status 账号状态
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int updateUserStatus(Long userId, String status) {
        return userMapper.lambda()
            .set(SysUser::getStatus, status)
            .eq(SysUser::getUserId, userId)
            .updateCount();
    }

    /**
     * 修改用户基本信息
     *
     * @param user 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @CacheEvict(cacheNames = CacheNames.SYS_NICKNAME, key = "#user.userId")
    @Override
    public int updateUserProfile(SysUserBo user) {
        normalizePhoneOrThrow(user);
        return withPhoneLock(user.getPhoneNumber(), () -> {
            ensurePhoneAvailable(user);
            return userMapper.lambda()
                .setIfPresent(SysUser::getNickName, user.getNickName())
                .setIfPresent(SysUser::getAvatar, user.getAvatar())
                .setIfPresent(SysUser::getPhoneNumber, user.getPhoneNumber())
                .setIfPresent(SysUser::getEmail, user.getEmail())
                .setIfPresent(SysUser::getGender, user.getGender())
                .eq(SysUser::getUserId, user.getUserId())
                .updateCount();
        });
    }

    @Override
    public int updateUserPhone(Long userId, String phoneNumber) {
        if (StringUtils.isBlank(phoneNumber)) {
            throw new ServiceException("手机号不能为空");
        }
        String normalized = PhoneNumberUtils.normalize(phoneNumber).normalized();
        return withPhoneLock(normalized, () -> {
            SysUserBo check = new SysUserBo();
            check.setUserId(userId);
            check.setPhoneNumber(normalized);
            ensurePhoneAvailable(check);
            int rows = userMapper.lambda()
                .set(SysUser::getPhoneNumber, normalized)
                .eq(SysUser::getUserId, userId)
                .updateCount();
            if (rows < 1) {
                throw new ServiceException("用户不存在");
            }
            return rows;
        });
    }

    private void normalizePhoneOrThrow(SysUserBo user) {
        if (user == null || StringUtils.isBlank(user.getPhoneNumber())) {
            return;
        }
        user.setPhoneNumber(PhoneNumberUtils.normalize(user.getPhoneNumber()).normalized());
    }

    private void ensurePhoneAvailable(SysUserBo user) {
        if (StringUtils.isNotBlank(user.getPhoneNumber()) && !checkPhoneUnique(user)) {
            throw new ServiceException("手机号码已存在");
        }
    }

    private <T> T inTransaction(Supplier<T> action) {
        if (transactionManager == null) {
            return action.get();
        }
        TransactionTemplate template = new TransactionTemplate(transactionManager);
        template.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRED);
        return template.execute(status -> action.get());
    }

    private <T> T withPhoneLock(String normalizedPhone, Supplier<T> action) {
        if (StringUtils.isBlank(normalizedPhone) || lockTemplate == null) {
            return action.get();
        }
        LockInfo lockInfo = lockTemplate.lock("sys:user:phone:" + normalizedPhone, -1L, -1L);
        if (lockInfo == null) {
            throw new ServiceException("业务处理中，请稍后再试...");
        }
        try {
            return action.get();
        } finally {
            lockTemplate.releaseLock(lockInfo);
        }
    }

    /**
     * 重置用户密码
     *
     * @param userId   用户ID
     * @param password 密码
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public int resetUserPwd(Long userId, String password) {
        return userMapper.lambda()
            .set(SysUser::getPassword, password)
            .eq(SysUser::getUserId, userId)
            .updateCount();
    }

    /**
     * 新增用户角色信息
     *
     * @param user  用户对象
     * @param clear 清除已存在的关联数据
     */
    private void insertUserRole(SysUserBo user, boolean clear) {
        this.insertUserRole(user.getUserId(), user.getRoleIds(), clear);
    }

    /**
     * 新增用户岗位信息
     *
     * @param user  用户对象
     * @param clear 清除已存在的关联数据
     */
    private void insertUserPost(SysUserBo user, boolean clear) {
        Long[] postIdArr = user.getPostIds();
        if (ArrayUtil.isEmpty(postIdArr)) {
            return;
        }
        List<Long> postIds = Arrays.asList(postIdArr);

        // 校验是否有权限操作这些岗位（含数据权限控制）
        if (postMapper.selectPostCount(postIds) != postIds.size()) {
            throw new ServiceException("没有权限访问岗位的数据");
        }

        // 是否清除旧的用户岗位绑定
        if (clear) {
            userPostMapper.lambda().eq(SysUserPost::getUserId, user.getUserId()).deleteCount();
        }

        // 构建用户岗位关联列表并批量插入
        List<SysUserPost> list = StreamUtils.toList(postIds,
            postId -> {
                SysUserPost up = new SysUserPost();
                up.setUserId(user.getUserId());
                up.setPostId(postId);
                return up;
            });
        userPostMapper.insertBatch(list);
    }

    /**
     * 新增用户角色信息
     *
     * @param userId  用户ID
     * @param roleIds 角色组
     * @param clear   清除已存在的关联数据
     */
    private void insertUserRole(Long userId, Long[] roleIds, boolean clear) {
        if (ArrayUtil.isEmpty(roleIds)) {
            return;
        }

        List<Long> roleList = new ArrayList<>(Arrays.asList(roleIds));

        // 非超级管理员，禁止包含超级管理员角色
        if (!LoginHelper.isSuperAdmin(userId)) {
            roleList.remove(SystemConstants.SUPER_ADMIN_ROLE_ID);
        }

        // 移除超管角色后若无剩余角色，说明仅选了超管角色且不允许分配，显式报错
        if (roleList.isEmpty()) {
            throw new ServiceException("不允许为普通用户分配超级管理员角色，请至少选择一个其他角色");
        }

        // 校验是否有权限访问这些角色（含数据权限控制）
        if (roleMapper.selectRoleCount(roleList) != roleList.size()) {
            throw new ServiceException("没有权限访问角色的数据");
        }

        // 是否清除原有绑定
        if (clear) {
            userRoleMapper.lambda().eq(SysUserRole::getUserId, userId).deleteCount();
        }

        // 批量插入用户-角色关联
        List<SysUserRole> list = StreamUtils.toList(roleList,
            roleId -> {
                SysUserRole ur = new SysUserRole();
                ur.setUserId(userId);
                ur.setRoleId(roleId);
                return ur;
            });
        userRoleMapper.insertBatch(list);
    }

    /**
     * 通过用户ID删除用户
     *
     * @param userId 用户ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteUserById(Long userId) {
        // 删除用户与角色关联
        userRoleMapper.lambda().eq(SysUserRole::getUserId, userId).deleteCount();
        // 删除用户与岗位表
        userPostMapper.lambda().eq(SysUserPost::getUserId, userId).deleteCount();
        // 防止更新失败导致的数据删除
        int flag = userMapper.deleteById(userId);
        if (flag < 1) {
            throw new ServiceException("删除用户失败!");
        }
        return flag;
    }

    /**
     * 批量删除用户信息
     *
     * @param userIds 需要删除的用户ID
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public int deleteUserByIds(Long[] userIds) {
        for (Long userId : userIds) {
            checkUserAllowed(userId);
            checkUserDataScope(userId);
        }
        List<Long> ids = List.of(userIds);
        // 删除用户与角色关联
        userRoleMapper.lambda().in(SysUserRole::getUserId, ids).delete();
        // 删除用户与岗位表
        userPostMapper.lambda().in(SysUserPost::getUserId, ids).delete();
        // 防止更新失败导致的数据删除
        int flag = userMapper.deleteByIds(ids);
        if (flag < 1) {
            throw new ServiceException("删除用户失败!");
        }
        return flag;
    }

    /**
     * 通过部门id查询当前部门所有用户
     *
     * @param deptId 部门ID
     * @return 用户信息集合信息
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<SysUserVo> selectUserListByDept(Long deptId) {
        return userMapper.selectUserList(userMapper.lambda()
            .eq(SysUser::getDeptId, deptId)
            .orderByAsc(SysUser::getUserId)
            .build());
    }

    /**
     * select user ids by role ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByRoleIds(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return List.of();
        }
        List<SysUserRole> userRoles = userRoleMapper.lambda()
            .select(SysUserRole::getUserId)
            .in(SysUserRole::getRoleId, roleIds)
            .list();
        Set<Long> userIds = StreamUtils.toSet(userRoles, SysUserRole::getUserId);
        return new ArrayList<>(userIds);
    }

    /**
     * 通过部门ID查询正常状态的用户ID。
     *
     * @param deptIds 部门ids
     * @return 用户ids
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByDeptIds(Collection<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return List.of();
        }
        List<SysUser> users = userMapper.lambda()
            .select(SysUser::getUserId)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .in(SysUser::getDeptId, deptIds)
            .list();
        return StreamUtils.toList(users, SysUser::getUserId);
    }

    /**
     * 通过岗位ID查询用户ID。
     *
     * @param postIds 岗位ids
     * @return 用户ids
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByPostIds(Collection<Long> postIds) {
        if (CollUtil.isEmpty(postIds)) {
            return List.of();
        }
        List<SysUserPost> userPosts = userPostMapper.lambda()
            .select(SysUserPost::getUserId)
            .in(SysUserPost::getPostId, postIds)
            .list();
        Set<Long> userIds = StreamUtils.toSet(userPosts, SysUserPost::getUserId);
        return new ArrayList<>(userIds);
    }

    /**
     * 通过用户ID查询用户账户
     *
     * @param userId 用户ID
     * @return 用户账户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Cacheable(cacheNames = CacheNames.SYS_USER_NAME, key = "#userId")
    @Override
    public String selectUserNameById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getUserName)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getUserName);
    }

    /**
     * 通过用户ID查询用户昵称
     *
     * @param userId 用户ID
     * @return 用户昵称
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    @Cacheable(cacheNames = CacheNames.SYS_NICKNAME, key = "#userId")
    public String selectNicknameById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getNickName)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getNickName);
    }

    /**
     * select nickname by ids
     *
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectNicknameByIds(String userIds) {
        List<String> list = new ArrayList<>();
        for (Long id : StringUtils.splitTo(userIds, Convert::toLong)) {
            String nickname = SpringUtils.getAopProxy(this).selectNicknameById(id);
            if (StringUtils.isNotBlank(nickname)) {
                list.add(nickname);
            }
        }
        return StringUtils.joinComma(list);
    }

    /**
     * 通过用户ID查询用户手机号
     *
     * @param userId 用户id
     * @return 用户手机号
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectPhonenumberById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getPhoneNumber)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getPhoneNumber);
    }

    /**
     * 通过用户ID查询用户邮箱
     *
     * @param userId 用户id
     * @return 用户邮箱
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectEmailById(Long userId) {
        SysUser sysUser = userMapper.lambda()
            .select(SysUser::getEmail)
            .eq(SysUser::getUserId, userId)
            .one();
        return ObjectUtils.notNullGetter(sysUser, SysUser::getEmail);
    }

}
