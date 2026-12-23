package com.ordering.service;

import com.ordering.config.BusinessException;
import com.ordering.config.ResourceNotFoundException;
import com.ordering.dto.AdminUserCreateRequest;
import com.ordering.dto.AdminUserSummaryResponse;
import com.ordering.dto.AdminUserUpdateRequest;
import com.ordering.dto.RoleUpsertRequest;
import com.ordering.model.AdminUser;
import com.ordering.model.Permission;
import com.ordering.model.Role;
import com.ordering.repository.AdminUserRepository;
import com.ordering.repository.RbacRepository;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RbacService {

    private static final Set<String> PROTECTED_ADMIN_PERMISSIONS = Set.of("ROLE_MANAGE", "USER_MANAGE");

    private final RbacRepository rbacRepository;
    private final AdminUserRepository adminUserRepository;
    private final PasswordEncoder passwordEncoder;

    public RbacService(
            RbacRepository rbacRepository,
            AdminUserRepository adminUserRepository,
            PasswordEncoder passwordEncoder
    ) {
        this.rbacRepository = rbacRepository;
        this.adminUserRepository = adminUserRepository;
        this.passwordEncoder = passwordEncoder;
    }

    public List<Permission> listPermissions() {
        return rbacRepository.findAllPermissions();
    }

    public List<Role> listRoles() {
        return rbacRepository.findAllRoles();
    }

    @Transactional
    public Role createRole(RoleUpsertRequest request) {
        String code = request.code().trim().toUpperCase(Locale.ROOT);
        if (rbacRepository.existsRoleByCode(code)) {
            throw new BusinessException("角色代碼已存在：" + code);
        }
        Long roleId = rbacRepository.insertRole(code, request.name().trim(), trimOrNull(request.description()));
        List<Long> permissionIds = resolvePermissionIds(request.permissionCodes());
        rbacRepository.replaceRolePermissions(roleId, permissionIds);
        return rbacRepository.findRoleById(roleId).orElseThrow();
    }

    @Transactional
    public Role updateRole(Long id, RoleUpsertRequest request) {
        Role existing = rbacRepository.findRoleById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到角色 ID：" + id));

        rbacRepository.updateRole(id, request.name().trim(), trimOrNull(request.description()));
        if (request.permissionCodes() != null) {
            List<String> sanitized = enforceSystemRoleSafety(existing, request.permissionCodes());
            rbacRepository.replaceRolePermissions(id, resolvePermissionIds(sanitized));
        }
        return rbacRepository.findRoleById(id).orElseThrow();
    }

    @Transactional
    public Role updateRolePermissions(Long id, List<String> permissionCodes) {
        Role existing = rbacRepository.findRoleById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到角色 ID：" + id));

        List<String> sanitized = enforceSystemRoleSafety(existing, permissionCodes);
        rbacRepository.replaceRolePermissions(id, resolvePermissionIds(sanitized));
        return rbacRepository.findRoleById(id).orElseThrow();
    }

    @Transactional
    public void deleteRole(Long id) {
        Role existing = rbacRepository.findRoleById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到角色 ID：" + id));
        if (existing.system()) {
            throw new BusinessException("系統內建角色「" + existing.name() + "」不可刪除");
        }
        int assignedUsers = adminUserRepository.countByRole(existing.code());
        if (assignedUsers > 0) {
            throw new BusinessException("角色「" + existing.name() + "」目前仍有 " + assignedUsers + " 位員工使用中，請先調整員工角色後再刪除");
        }
        rbacRepository.deleteRoleById(id);
    }

    public List<AdminUserSummaryResponse> listUsers() {
        return adminUserRepository.findAll().stream()
                .map(this::toSummary)
                .toList();
    }

    @Transactional
    public AdminUserSummaryResponse createUser(AdminUserCreateRequest request) {
        String username = request.username().trim();
        String roleCode = request.role().trim().toUpperCase(Locale.ROOT);
        if (!rbacRepository.existsRoleByCode(roleCode)) {
            throw new BusinessException("指定的角色不存在：" + roleCode);
        }
        if (adminUserRepository.findByUsername(username).isPresent()) {
            throw new BusinessException("帳號名稱已存在：" + username);
        }
        String hash = passwordEncoder.encode(request.password());
        boolean active = request.active() == null || request.active();
        AdminUser created = adminUserRepository.insert(username, hash, request.displayName().trim(), roleCode, active);
        return toSummary(created);
    }

    @Transactional
    public AdminUserSummaryResponse updateUser(Long id, AdminUserUpdateRequest request, String actorUsername) {
        AdminUser target = adminUserRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到員工帳號 ID：" + id));

        String roleCode = request.role().trim().toUpperCase(Locale.ROOT);
        if (!rbacRepository.existsRoleByCode(roleCode)) {
            throw new BusinessException("指定的角色不存在：" + roleCode);
        }
        boolean nextActive = request.active() == null ? target.active() : request.active();
        if (target.username().equals(actorUsername) && !nextActive) {
            throw new BusinessException("不可停用目前正在登入的自身帳號");
        }

        String newHash = null;
        if (request.newPassword() != null && !request.newPassword().isBlank()) {
            newHash = passwordEncoder.encode(request.newPassword());
        }
        AdminUser updated = adminUserRepository.update(
                id,
                request.displayName().trim(),
                roleCode,
                nextActive,
                newHash
        ).orElseThrow(() -> new ResourceNotFoundException("找不到員工帳號 ID：" + id));
        return toSummary(updated);
    }

    @Transactional
    public AdminUserSummaryResponse toggleUserActive(Long id, boolean active, String actorUsername) {
        AdminUser target = adminUserRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到員工帳號 ID：" + id));
        if (target.username().equals(actorUsername) && !active) {
            throw new BusinessException("不可停用目前正在登入的自身帳號");
        }
        AdminUser updated = adminUserRepository.updateActive(id, active)
                .orElseThrow(() -> new ResourceNotFoundException("找不到員工帳號 ID：" + id));
        return toSummary(updated);
    }

    @Transactional
    public void deleteUser(Long id, String actorUsername) {
        AdminUser target = adminUserRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("找不到員工帳號 ID：" + id));
        if (target.username().equals(actorUsername)) {
            throw new BusinessException("不可刪除目前正在登入的自身帳號");
        }
        if ("admin".equalsIgnoreCase(target.username())) {
            throw new BusinessException("預設超級管理員帳號 admin 不可刪除");
        }
        adminUserRepository.deleteById(id);
    }

    private List<String> enforceSystemRoleSafety(Role role, List<String> requestedCodes) {
        Set<String> normalized = new LinkedHashSet<>();
        if (requestedCodes != null) {
            for (String code : requestedCodes) {
                if (code != null && !code.isBlank()) {
                    normalized.add(code.trim().toUpperCase(Locale.ROOT));
                }
            }
        }
        if (role.system()) {
            normalized.addAll(PROTECTED_ADMIN_PERMISSIONS);
        }
        return List.copyOf(normalized);
    }

    private List<Long> resolvePermissionIds(List<String> permissionCodes) {
        if (permissionCodes == null || permissionCodes.isEmpty()) {
            return List.of();
        }
        List<String> distinctCodes = permissionCodes.stream()
                .filter(c -> c != null && !c.isBlank())
                .map(c -> c.trim().toUpperCase(Locale.ROOT))
                .distinct()
                .toList();
        List<Long> ids = rbacRepository.findPermissionIdsByCodes(distinctCodes);
        if (ids.size() != distinctCodes.size()) {
            throw new BusinessException("包含無效或不存在的權限代碼，請重新整理後再試");
        }
        return ids;
    }

    private AdminUserSummaryResponse toSummary(AdminUser user) {
        return new AdminUserSummaryResponse(
                user.id(),
                user.username(),
                user.displayName(),
                user.role(),
                user.roleName(),
                user.active(),
                user.createdAt(),
                user.updatedAt()
        );
    }

    private String trimOrNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
