package com.folypay.system.dubbo;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.collection.CollUtil;
import cn.hutool.core.lang.Opt;
import cn.hutool.core.util.ObjectUtil;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import com.folypay.common.core.constant.SystemConstants;
import com.folypay.common.core.enums.UserStatus;
import com.folypay.common.core.exception.ServiceException;
import com.folypay.common.core.exception.user.UserException;
import com.folypay.common.core.utils.MapstructUtils;
import com.folypay.common.core.utils.PhoneNumberUtils;
import com.folypay.common.core.utils.StreamUtils;
import com.folypay.common.core.utils.StringUtils;
import com.folypay.common.core.utils.ThreadUtils;
import com.folypay.common.mybatis.helper.DataPermissionHelper;
import com.folypay.system.api.RemoteUserService;
import com.folypay.system.api.domain.bo.RemoteUserBo;
import com.folypay.system.api.domain.vo.RemoteUserVo;
import com.folypay.system.api.model.LoginUser;
import com.folypay.system.api.model.PostDTO;
import com.folypay.system.api.model.RoleDTO;
import com.folypay.system.api.model.XcxLoginUser;
import com.folypay.system.domain.SysUser;
import com.folypay.system.domain.bo.SysUserBo;
import com.folypay.system.domain.vo.SysDeptVo;
import com.folypay.system.domain.vo.SysPostVo;
import com.folypay.system.domain.vo.SysRoleVo;
import com.folypay.system.domain.vo.SysUserVo;
import com.folypay.system.mapper.SysUserMapper;
import com.folypay.system.service.*;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.*;

/**
 * 用户服务
 *
 * @author xiongdun
 * @since 2026/12/12
 */
@RequiredArgsConstructor
@Service
@DubboService
public class RemoteUserServiceImpl implements RemoteUserService {

    private final ISysUserService userService;
    private final ISysPermissionService permissionService;
    private final ISysConfigService configService;
    private final ISysRoleService roleService;
    private final ISysDeptService deptService;
    private final ISysPostService postService;
    private final SysUserMapper userMapper;

    /**
     * 通过用户名查询用户信息
     *
     * @param username 用户名
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoginUser getUserInfo(String username) throws UserException {
        SysUserVo sysUser = userMapper.lambda().eq(SysUser::getUserName, username).voOne();
        if (ObjectUtil.isNull(sysUser) && PhoneNumberUtils.isValid(username)) {
            List<SysUserVo> byPhone = userMapper.lambda()
                .in(SysUser::getPhoneNumber, PhoneNumberUtils.lookupCandidates(username))
                .voList();
            sysUser = byPhone.size() == 1 ? byPhone.get(0) : null;
        }
        if (ObjectUtil.isNull(sysUser)) {
            throw new UserException("user.not.exists", username);
        }
        if (StringUtils.equals(UserStatus.DISABLE.getCode(), sysUser.getStatus())) {
            throw new UserException("user.blocked", username);
        }
        return buildLoginUser(sysUser);
    }

    /**
     * 通过用户id查询用户信息
     *
     * @param userId 用户id
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoginUser getUserInfo(Long userId) throws UserException {
        SysUserVo sysUser = userMapper.selectVoById(userId);
        if (ObjectUtil.isNull(sysUser)) {
            throw new UserException("user.not.exists", "");
        }
        if (StringUtils.equals(UserStatus.DISABLE.getCode(), sysUser.getStatus())) {
            throw new UserException("user.blocked", sysUser.getUserName());
        }
        // 框架登录不限制从什么表查询 只要最终构建出 LoginUser 即可
        // 此处可根据登录用户的数据不同 自行创建 loginUser 属性不够用继承扩展就行了
        return buildLoginUser(sysUser);
    }

    /**
     * 通过手机号查询用户信息
     *
     * @param phoneNumber 手机号
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoginUser getUserInfoByPhoneNumber(String phoneNumber) throws UserException {
        if (!PhoneNumberUtils.isValid(phoneNumber)) {
            throw new UserException("user.not.exists", phoneNumber);
        }
        List<SysUserVo> byPhone = userMapper.lambda()
            .in(SysUser::getPhoneNumber, PhoneNumberUtils.lookupCandidates(phoneNumber))
            .voList();
        SysUserVo sysUser = byPhone.size() == 1 ? byPhone.get(0) : null;
        if (ObjectUtil.isNull(sysUser)) {
            throw new UserException("user.not.exists", phoneNumber);
        }
        if (StringUtils.equals(UserStatus.DISABLE.getCode(), sysUser.getStatus())) {
            throw new UserException("user.blocked", phoneNumber);
        }
        // 框架登录不限制从什么表查询 只要最终构建出 LoginUser 即可
        // 此处可根据登录用户的数据不同 自行创建 loginUser 属性不够用继承扩展就行了
        return buildLoginUser(sysUser);
    }

    /**
     * 通过邮箱查询用户信息
     *
     * @param email 邮箱
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public LoginUser getUserInfoByEmail(String email) throws UserException {
        SysUserVo user = userMapper.lambda().eq(SysUser::getEmail, email).voOne();
        if (ObjectUtil.isNull(user)) {
            throw new UserException("user.not.exists", email);
        }
        if (StringUtils.equals(UserStatus.DISABLE.getCode(), user.getStatus())) {
            throw new UserException("user.blocked", email);
        }
        // 框架登录不限制从什么表查询 只要最终构建出 LoginUser 即可
        // 此处可根据登录用户的数据不同 自行创建 loginUser 属性不够用继承扩展就行了
        return buildLoginUser(user);
    }

    /**
     * 通过openid查询用户信息
     *
     * @param openid openid
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public XcxLoginUser getUserInfoByOpenid(String openid) throws UserException {
        // todo 自行实现 userService.selectUserByOpenid(openid);
        SysUser sysUser = new SysUser();
        if (ObjectUtil.isNull(sysUser)) {
            // todo 用户不存在 业务逻辑自行实现
        }
        if (StringUtils.equals(UserStatus.DISABLE.getCode(), sysUser.getStatus())) {
            // todo 用户已被停用 业务逻辑自行实现
        }
        // 框架登录不限制从什么表查询 只要最终构建出 LoginUser 即可
        // 此处可根据登录用户的数据不同 自行创建 loginUser 属性不够用继承扩展就行了
        XcxLoginUser loginUser = new XcxLoginUser();
        loginUser.setUserId(sysUser.getUserId());
        loginUser.setUsername(sysUser.getUserName());
        loginUser.setNickname(sysUser.getNickName());
        loginUser.setUserType(sysUser.getUserType());
        loginUser.setOpenid(openid);
        return loginUser;
    }

    /**
     * 注册用户信息
     *
     * @param remoteUserBo 用户信息
     * @return 结果
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Boolean registerUserInfo(RemoteUserBo remoteUserBo) throws UserException, ServiceException {
        SysUserBo sysUserBo = MapstructUtils.convert(remoteUserBo, SysUserBo.class);
        String username = sysUserBo.getUserName();
        if (!(StringUtils.equals("true", configService.selectConfigByKey("sys.account.registerUser")))) {
            throw new ServiceException("当前系统没有开启注册功能");
        }
        boolean exist = userMapper.lambda()
            .eq(SysUser::getUserName, sysUserBo.getUserName())
            .exists();
        if (exist) {
            throw new UserException("user.register.save.error", username);
        }
        return userService.registerUser(sysUserBo);
    }

    @Override
    public Boolean bindUserPhone(Long userId, String phoneNumber) throws UserException, ServiceException {
        if (userId == null) {
            throw new UserException("user.not.exists", "");
        }
        SysUserVo user = userMapper.selectVoById(userId);
        if (ObjectUtil.isNull(user)) {
            throw new UserException("user.not.exists", "");
        }
        return userService.updateUserPhone(userId, phoneNumber) > 0;
    }

    /**
     * 通过用户ID查询用户账户
     *
     * @param userId 用户ID
     * @return 用户账户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectUserNameById(Long userId) {
        return userService.selectUserNameById(userId);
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
    public String selectNicknameById(Long userId) {
        return userService.selectNicknameById(userId);
    }

    /**
     * 通过用户ID查询用户账户
     *
     * @param userIds 用户ID 多个用逗号隔开
     * @return 用户账户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public String selectNicknameByIds(String userIds) {
        return userService.selectNicknameByIds(userIds);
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
        return userService.selectPhonenumberById(userId);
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
        return userService.selectEmailById(userId);
    }

    /**
     * 构建登录用户
     */
    private LoginUser buildLoginUser(SysUserVo userVo) {
        LoginUser loginUser = new LoginUser();
        Long userId = userVo.getUserId();
        loginUser.setUserId(userId);
        loginUser.setDeptId(userVo.getDeptId());
        loginUser.setUsername(userVo.getUserName());
        loginUser.setNickname(userVo.getNickName());
        loginUser.setPassword(userVo.getPassword());
        loginUser.setUserType(userVo.getUserType());
        if (ObjectUtil.isNotNull(userVo.getDeptId())) {
            Opt<SysDeptVo> deptOpt = Opt.of(userVo.getDeptId()).map(deptService::selectDeptById);
            loginUser.setDeptName(deptOpt.map(SysDeptVo::getDeptName).orElse(StringUtils.EMPTY));
            loginUser.setDeptCategory(deptOpt.map(SysDeptVo::getDeptCategory).orElse(StringUtils.EMPTY));
        }
        ThreadUtils.virtualInvokeAll(() -> {
            loginUser.setMenuPermission(permissionService.getMenuPermission(userId));
        }, () -> {
            loginUser.setRolePermission(permissionService.getRolePermission(userId));
        }, () -> {
            List<SysRoleVo> roles = roleService.selectRolesByUserId(userId);
            List<RoleDTO> roleDtos = BeanUtil.copyToList(roles, RoleDTO.class);
            loginUser.setRoles(roleDtos);
            loginUser.setDataScopeRoleMap(permissionService.getDataScopeRoleMap(roleDtos));
        }, () -> {
            List<SysPostVo> posts = postService.selectPostsByUserId(userId);
            loginUser.setPosts(BeanUtil.copyToList(posts, PostDTO.class));
        });
        return loginUser;
    }

    /**
     * 更新用户信息
     *
     * @param userId 用户ID
     * @param ip     IP地址
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public void recordLoginInfo(Long userId, String ip) {
        SysUser sysUser = new SysUser();
        sysUser.setUserId(userId);
        sysUser.setLoginIp(ip);
        sysUser.setLoginDate(LocalDateTime.now());
        sysUser.setUpdateBy(userId);
        DataPermissionHelper.ignore(() -> userMapper.updateById(sysUser));
    }

    /**
     * 通过用户ID查询用户列表
     *
     * @param userIds 用户ids
     * @return 用户列表
     * @see com.folypay.system.domain.convert.SysUserVoConvert
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteUserVo> selectListByIds(Collection<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return List.of();
        }
        List<SysUserVo> list = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getDeptId, SysUser::getUserName,
                SysUser::getNickName, SysUser::getUserType, SysUser::getEmail,
                SysUser::getPhoneNumber, SysUser::getGender, SysUser::getStatus,
                SysUser::getCreateTime)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .in(SysUser::getUserId, userIds)
            .voList();
        return MapstructUtils.convert(list, RemoteUserVo.class);
    }

    /**
     * 通过角色ID查询用户ID
     *
     * @param roleIds 角色ids
     * @return 用户ids
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByRoleIds(Collection<Long> roleIds) {
        if (CollUtil.isEmpty(roleIds)) {
            return List.of();
        }
        return userService.selectUserIdsByRoleIds(roleIds);
    }

    /**
     * 通过角色ID查询用户
     *
     * @param roleIds 角色ids
     * @return 用户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteUserVo> selectUsersByRoleIds(Collection<Long> roleIds) {
        return selectListByIds(selectUserIdsByRoleIds(roleIds));
    }

    /**
     * 通过部门ID查询用户
     *
     * @param deptIds 部门ids
     * @return 用户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteUserVo> selectUsersByDeptIds(Collection<Long> deptIds) {
        if (CollUtil.isEmpty(deptIds)) {
            return List.of();
        }
        List<SysUser> list = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getUserName, SysUser::getNickName, SysUser::getEmail, SysUser::getPhoneNumber)
            .eq(SysUser::getStatus, SystemConstants.NORMAL)
            .in(SysUser::getDeptId, deptIds)
            .list();
        return BeanUtil.copyToList(list, RemoteUserVo.class);
    }

    /**
     * 通过部门ID查询用户ID
     *
     * @param deptIds 部门ids
     * @return 用户ids
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByDeptIds(Collection<Long> deptIds) {
        return userService.selectUserIdsByDeptIds(deptIds);
    }

    /**
     * 通过岗位ID查询用户
     *
     * @param postIds 岗位ids
     * @return 用户
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<RemoteUserVo> selectUsersByPostIds(Collection<Long> postIds) {
        return selectListByIds(selectUserIdsByPostIds(postIds));
    }

    /**
     * 通过岗位ID查询用户ID
     *
     * @param postIds 岗位ids
     * @return 用户ids
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public List<Long> selectUserIdsByPostIds(Collection<Long> postIds) {
        return userService.selectUserIdsByPostIds(postIds);
    }

    /**
     * 根据用户 ID 列表查询用户昵称映射关系
     *
     * @param userIds 用户 ID 列表
     * @return Map，其中 key 为用户 ID，value 为对应的用户昵称
     * @author xiongdun
     * @since 2026/12/12
     */
    @Override
    public Map<Long, String> selectUserNicksByIds(Collection<Long> userIds) {
        if (CollUtil.isEmpty(userIds)) {
            return Map.of();
        }
        List<SysUser> list = userMapper.lambda()
            .select(SysUser::getUserId, SysUser::getNickName)
            .in(SysUser::getUserId, userIds)
            .list();
        return StreamUtils.toMap(list, SysUser::getUserId, SysUser::getNickName);
    }

}
