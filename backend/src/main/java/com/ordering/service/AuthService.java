package com.ordering.service;

import com.ordering.config.ResourceNotFoundException;
import com.ordering.dto.AdminProfileResponse;
import com.ordering.dto.LoginRequest;
import com.ordering.dto.LoginResponse;
import com.ordering.model.AdminUser;
import com.ordering.repository.AdminUserRepository;
import com.ordering.repository.RbacRepository;
import com.ordering.security.JwtService;
import java.util.List;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final AdminUserRepository adminUserRepository;
    private final RbacRepository rbacRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(
            AdminUserRepository adminUserRepository,
            RbacRepository rbacRepository,
            PasswordEncoder passwordEncoder,
            JwtService jwtService
    ) {
        this.adminUserRepository = adminUserRepository;
        this.rbacRepository = rbacRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public LoginResponse login(LoginRequest request) {
        AdminUser admin = adminUserRepository.findByUsername(request.username().trim())
                .orElseThrow(() -> new BadCredentialsException("帳號或密碼錯誤"));

        if (!admin.active()) {
            throw new BadCredentialsException("此帳號已停用，請聯繫系統管理員");
        }

        if (!passwordEncoder.matches(request.password(), admin.passwordHash())) {
            throw new BadCredentialsException("帳號或密碼錯誤");
        }

        String token = jwtService.generateToken(admin.id(), admin.username(), admin.role());
        List<String> permissions = rbacRepository.findPermissionCodesByRoleCode(admin.role());
        AdminProfileResponse profile = new AdminProfileResponse(
                admin.id(),
                admin.username(),
                admin.displayName(),
                admin.role(),
                admin.roleName(),
                permissions
        );
        return new LoginResponse(token, "Bearer", jwtService.getExpirationMs(), profile);
    }

    public AdminProfileResponse getProfile(String username) {
        AdminUser admin = adminUserRepository.findByUsername(username)
                .orElseThrow(() -> new ResourceNotFoundException("找不到管理員帳號：" + username));
        List<String> permissions = rbacRepository.findPermissionCodesByRoleCode(admin.role());
        return new AdminProfileResponse(
                admin.id(),
                admin.username(),
                admin.displayName(),
                admin.role(),
                admin.roleName(),
                permissions
        );
    }
}
