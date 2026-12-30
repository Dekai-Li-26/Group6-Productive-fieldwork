package com.lidekai.smartpool.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.PasswordUtil;
import com.lidekai.smartpool.common.SessionKeys;
import com.lidekai.smartpool.entity.SysUser;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;

import java.util.Locale;
import java.util.regex.Pattern;

/**
 * 统一认证服务：自助注册与登录。后续其他模块只使用 LoginUser / HttpSession，
 * 不要在前端传入 userId 或 role 作为可信身份。
 */
@Service
public class AuthService {

    private static final Pattern USERNAME_PATTERN = Pattern.compile("^[A-Za-z][A-Za-z0-9_]{2,19}$");
    private static final Pattern PASSWORD_PATTERN = Pattern.compile("^(?=.*[A-Za-z])(?=.*\\d)\\S{6,32}$");
    private static final int MIN_REAL_NAME_LENGTH = 2;
    private static final int MAX_REAL_NAME_LENGTH = 20;

    private final SysUserMapper userMapper;

    public AuthService(SysUserMapper userMapper) {
        this.userMapper = userMapper;
    }

    public LoginUser login(String username, String password, HttpServletRequest request) {
        String normalizedUsername = normalizeUsername(username);
        if (normalizedUsername.isEmpty() || password == null || password.isEmpty()) {
            throw new BusinessException(400, "用户名和密码不能为空");
        }
        SysUser user = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, normalizedUsername));
        if (user == null || !PasswordUtil.matches(password, user.getPassword())) {
            throw new BusinessException(401, "用户名或密码错误");
        }
        LoginUser loginUser = new LoginUser(user.getId(), user.getUsername(),
                user.getRealName(), user.getRole());
        // 登录成功后更换会话，清除上一位用户留下的会话内容（例如 AI 历史与待确认操作），
        // 同时避免登录前后复用同一个 Session ID。
        HttpSession oldSession = request.getSession(false);
        if (oldSession != null) {
            oldSession.invalidate();
        }
        HttpSession session = request.getSession(true);
        session.setAttribute(SessionKeys.LOGIN_USER, loginUser);
        return loginUser;
    }

    public LoginUser register(String username, String password, String realName) {
        String trimmedUsername = username == null ? "" : username.trim();
        if (!USERNAME_PATTERN.matcher(trimmedUsername).matches()) {
            throw new BusinessException(400, "用户名需为 3-20 位字母、数字或下划线，且以字母开头");
        }
        String canonicalUsername = trimmedUsername.toLowerCase(Locale.ROOT);
        if (password == null || !PASSWORD_PATTERN.matcher(password).matches()) {
            throw new BusinessException(400, "密码需为 6-32 位，且同时包含字母和数字");
        }
        String normalizedRealName = realName == null ? "" : realName.trim();
        if (normalizedRealName.length() < MIN_REAL_NAME_LENGTH
                || normalizedRealName.length() > MAX_REAL_NAME_LENGTH) {
            throw new BusinessException(400, "姓名长度需为 2-20 个字符");
        }
        SysUser existing = userMapper.selectOne(new LambdaQueryWrapper<SysUser>()
                .eq(SysUser::getUsername, canonicalUsername));
        if (existing != null) {
            throw new BusinessException(409, "用户名已被注册");
        }

        SysUser user = new SysUser();
        user.setUsername(canonicalUsername);
        // 只保存 PBKDF2 哈希，不保存明文密码。
        user.setPassword(PasswordUtil.hash(password));
        user.setRealName(normalizedRealName);
        // 自助注册只能创建普通用户，忽略任何前端传入的角色。
        user.setRole(Constants.ROLE_USER);
        try {
            userMapper.insert(user);
        } catch (DuplicateKeyException ex) {
            // 并发注册时由数据库唯一索引兜底，再统一返回 409。
            throw new BusinessException(409, "用户名已被注册");
        }
        return new LoginUser(user.getId(), user.getUsername(), user.getRealName(), user.getRole());
    }

    public void logout(HttpSession session) {
        // 销毁整个会话，避免切换账号后读到上一位用户的 AI 历史和待确认操作。
        session.invalidate();
    }

    public LoginUser current(HttpSession session) {
        Object value = session.getAttribute(SessionKeys.LOGIN_USER);
        if (value instanceof LoginUser user) {
            return user;
        }
        throw new BusinessException(401, "未登录或登录已过期");
    }

    private String normalizeUsername(String username) {
        return username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
    }
}
