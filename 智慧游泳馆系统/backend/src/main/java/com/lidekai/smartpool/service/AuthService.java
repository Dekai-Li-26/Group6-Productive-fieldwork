package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.PasswordUtil;
import com.lidekai.smartpool.common.SessionKeys;
import com.lidekai.smartpool.entity.SysUser;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.SysUserMapper;
import jakarta.servlet.http.HttpSession;
import org.springframework.stereotype.Service;

/**
 * 统一登录服务。后续其他模块只使用 LoginUser / HttpSession，
 * 不要在前端传入 userId 或 role 作为可信身份。
 */
@Service
public class AuthService {

    private final SysUserMapper userMapper;

    public AuthService(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public LoginUser login(String username, String password, HttpSession session) {
        if (username == null || username.isBlank() || password == null || password.isEmpty()) {
            throw new BusinessException(400, "用户名和密码不能为空");
        }
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, username.trim()));
        if (user == null || !PasswordUtil.matches(password, user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(),
                user.getRealName(), user.getRole());
        session.setAttribute(SessionKeys.LOGIN_USER, loginUser);
        return loginUser;
    }

    public void logout(HttpSession session) {
        session.removeAttribute(SessionKeys.LOGIN_USER);
    }

    public LoginUser current(HttpSession session) {
        Object value = session.getAttribute(SessionKeys.LOGIN_USER);
        if (value instanceof LoginUser user) {
            return user;
        }
        throw new BusinessException(401, "未登录或登录已过期");
    }
}
