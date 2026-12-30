package com.lidekai.smartpool.service;

import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.PasswordUtil;
import com.lidekai.smartpool.common.SessionKeys;
import com.lidekai.smartpool.entity.SysUser;
import com.lidekai.smartpool.exception.BusinessException;
import com.lidekai.smartpool.mapper.SysUserMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuthServiceTest {

    private SysUserMapper userMapper;
    private AuthService authService;

    @BeforeEach
    void setUp() {
        userMapper = mock(SysUserMapper.class);
        authService = new AuthService(userMapper);
    }

    @Test
    void registerCreatesNormalUserWithHashedPasswordAndNormalizedFields() {
        when(userMapper.selectOne(any())).thenReturn(null);
        doAnswer(invocation -> {
            SysUser user = invocation.getArgument(0);
            user.setId(7L);
            return 1;
        }).when(userMapper).insert(any(SysUser.class));

        LoginUser result = authService.register("  NewUser_01  ", "Passw0rd", "  测试用户  ");

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(userMapper).insert(captor.capture());
        SysUser saved = captor.getValue();
        assertEquals(7L, result.id());
        assertEquals("newuser_01", result.username());
        assertEquals("测试用户", result.realName());
        assertEquals("USER", result.role());
        assertEquals("newuser_01", saved.getUsername());
        assertEquals("测试用户", saved.getRealName());
        assertEquals("USER", saved.getRole());
        assertFalse(saved.getPassword().equals("Passw0rd"));
        assertTrue(saved.getPassword().startsWith("pbkdf2-sha256$"));
        assertTrue(PasswordUtil.matches("Passw0rd", saved.getPassword()));
    }

    @Test
    void registerRejectsInvalidUsernames() {
        List<String> invalidUsernames = List.of(
                "", "  ", "ab", "1admin", "bad name", "张三", "abcdefghijklmnopqrstu");

        for (String username : invalidUsernames) {
            BusinessException error = assertThrows(BusinessException.class,
                    () -> authService.register(username, "Passw0rd", "测试用户"));
            assertEquals(400, error.getCode());
            assertEquals("用户名需为 3-20 位字母、数字或下划线，且以字母开头", error.getMessage());
        }
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void registerRejectsWeakPasswords() {
        List<String> invalidPasswords = List.of(
                "Abc12", "abcdefgh", "12345678", "Abc 1234", "abcdefghijklmnopqrstuvwxyz1234567");

        for (String password : invalidPasswords) {
            BusinessException error = assertThrows(BusinessException.class,
                    () -> authService.register("newuser", password, "测试用户"));
            assertEquals(400, error.getCode());
            assertEquals("密码需为 6-32 位，且同时包含字母和数字", error.getMessage());
        }
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void registerRejectsInvalidRealNames() {
        List<String> invalidNames = List.of("", "   ", "A", "a".repeat(21));

        for (String realName : invalidNames) {
            BusinessException error = assertThrows(BusinessException.class,
                    () -> authService.register("newuser", "Passw0rd", realName));
            assertEquals(400, error.getCode());
            assertEquals("姓名长度需为 2-20 个字符", error.getMessage());
        }
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void registerRejectsDuplicateUsername() {
        SysUser existing = new SysUser();
        existing.setUsername("user");
        when(userMapper.selectOne(any())).thenReturn(existing);

        BusinessException error = assertThrows(BusinessException.class,
                () -> authService.register("User", "Passw0rd", "测试用户"));

        assertEquals(409, error.getCode());
        assertEquals("用户名已被注册", error.getMessage());
        verify(userMapper, never()).insert(any(SysUser.class));
    }

    @Test
    void registerTranslatesDuplicateKeyRaceTo409() {
        when(userMapper.selectOne(any())).thenReturn(null);
        when(userMapper.insert(any(SysUser.class))).thenThrow(new DuplicateKeyException("duplicate username"));

        BusinessException error = assertThrows(BusinessException.class,
                () -> authService.register("newuser", "Passw0rd", "测试用户"));

        assertEquals(409, error.getCode());
        assertEquals("用户名已被注册", error.getMessage());
    }

    @Test
    void loginNormalizesUsernameAndRotatesSession() {
        SysUser stored = new SysUser();
        stored.setId(3L);
        stored.setUsername("admin");
        stored.setPassword(PasswordUtil.hash("admin123"));
        stored.setRealName("系统管理员");
        stored.setRole("ADMIN");
        when(userMapper.selectOne(any())).thenReturn(stored);

        HttpServletRequest request = mock(HttpServletRequest.class);
        HttpSession oldSession = mock(HttpSession.class);
        HttpSession newSession = mock(HttpSession.class);
        when(request.getSession(false)).thenReturn(oldSession);
        when(request.getSession(true)).thenReturn(newSession);

        LoginUser result = authService.login("  ADMIN  ", "admin123", request);

        assertEquals(3L, result.id());
        assertEquals("admin", result.username());
        assertEquals("ADMIN", result.role());
        verify(oldSession).invalidate();
        verify(newSession).setAttribute(SessionKeys.LOGIN_USER, result);
    }
}
