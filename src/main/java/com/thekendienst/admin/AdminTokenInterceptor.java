package com.thekendienst.admin;

import org.springframework.http.HttpStatus;
import org.springframework.web.servlet.HandlerInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

/** Protects all /api/admin/** endpoints except /api/admin/unlock. */
public class AdminTokenInterceptor implements HandlerInterceptor {

    private final AdminTokenService tokenService;

    public AdminTokenInterceptor(AdminTokenService tokenService) {
        this.tokenService = tokenService;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        String token = request.getHeader(AdminAuth.HEADER);
        if (tokenService.isValid(token)) {
            return true;
        }
        response.sendError(HttpStatus.UNAUTHORIZED.value(), "admin token required");
        return false;
    }
}
