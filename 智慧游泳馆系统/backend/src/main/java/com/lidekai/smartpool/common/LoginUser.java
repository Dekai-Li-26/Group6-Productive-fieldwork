package com.lidekai.smartpool.common;

import java.io.Serializable;

/**
 * 登录后保存在 Session 中的用户信息，不包含密码。
 */
public record LoginUser(Long id, String username, String realName, String role)
        implements Serializable {

    public boolean hasAdminRole() {
        return Constants.ROLE_ADMIN.equals(role);
    }
}
