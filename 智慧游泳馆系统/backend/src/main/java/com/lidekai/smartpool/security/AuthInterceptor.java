package com.lidekai.smartpool.security;

import com.lidekai.smartpool.common.Constants;
import com.lidekai.smartpool.common.LoginUser;
import com.lidekai.smartpool.common.SessionKeys;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.core.annotation.AnnotatedElementUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.method.HandlerMethod;
import org.springframework.web.servlet.HandlerInterceptor;

import java.io.IOException;

/**
 * 登录校验和 @AdminOnly 角色校验。
 * 登录成功后，用户信息保存在 Session 的 SessionKeys.LOGIN_USER 中。
 */
@Component
public class AuthInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws IOException {
        if ("OPTIONS".equalsIgnoreCase(request.getMethod())) {
            return true;
        }

        HttpSession session = request.getSession(false);
        Object login = session == null ? null : session.getAttribute(SessionKeys.LOGIN_USER);
        if (!(login instanceof LoginUser user)) {
            writeError(response, 401, "未登录或登录已过期");
            return false;
        }

        if (handler instanceof HandlerMethod handlerMethod) {
            boolean adminOnly = AnnotatedElementUtils.hasAnnotation(handlerMethod.getMethod(), AdminOnly.class)
                    || AnnotatedElementUtils.hasAnnotation(handlerMethod.getBeanType(), AdminOnly.class);
            if (adminOnly && !Constants.ROLE_ADMIN.equals(user.role())) {
                writeError(response, 403, "无权限执行该操作");
                return false;
            }
        }
        return true;
    }

    private void writeError(HttpServletResponse response, int status, String message) throws IOException {
        response.setStatus(status);
        response.setCharacterEncoding("UTF-8");
        response.setContentType("application/json;charset=UTF-8");
        response.getWriter().write("{\"code\":" + status
                + ",\"message\":\"" + message + "\",\"data\":null}");
    }
}
