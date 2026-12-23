package com.ordering.controller;

import com.ordering.dto.AdminUserCreateRequest;
import com.ordering.dto.AdminUserSummaryResponse;
import com.ordering.dto.AdminUserUpdateRequest;
import com.ordering.dto.RoleUpsertRequest;
import com.ordering.dto.ToggleUserStatusRequest;
import com.ordering.dto.UpdateRolePermissionsRequest;
import com.ordering.model.Permission;
import com.ordering.model.Role;
import com.ordering.service.RbacService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/rbac")
@Tag(name = "Admin RBAC API", description = "角色權限矩陣與員工帳號管理")
public class AdminRbacController {

    private final RbacService rbacService;

    public AdminRbacController(RbacService rbacService) {
        this.rbacService = rbacService;
    }

    @GetMapping("/permissions")
    @PreAuthorize("hasAnyAuthority('ROLE_MANAGE', 'USER_MANAGE')")
    public List<Permission> permissions() {
        return rbacService.listPermissions();
    }

    @GetMapping("/roles")
    @PreAuthorize("hasAnyAuthority('ROLE_MANAGE', 'USER_MANAGE')")
    public List<Role> roles() {
        return rbacService.listRoles();
    }

    @PostMapping("/roles")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public ResponseEntity<Role> createRole(@Valid @RequestBody RoleUpsertRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rbacService.createRole(body));
    }

    @PutMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public Role updateRole(@PathVariable Long id, @Valid @RequestBody RoleUpsertRequest body) {
        return rbacService.updateRole(id, body);
    }

    @PutMapping("/roles/{id}/permissions")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    public Role updateRolePermissions(
            @PathVariable Long id,
            @Valid @RequestBody UpdateRolePermissionsRequest body
    ) {
        return rbacService.updateRolePermissions(id, body.permissionCodes());
    }

    @DeleteMapping("/roles/{id}")
    @PreAuthorize("hasAuthority('ROLE_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteRole(@PathVariable Long id) {
        rbacService.deleteRole(id);
    }

    @GetMapping("/users")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public List<AdminUserSummaryResponse> users() {
        return rbacService.listUsers();
    }

    @PostMapping("/users")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public ResponseEntity<AdminUserSummaryResponse> createUser(
            @Valid @RequestBody AdminUserCreateRequest body
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(rbacService.createUser(body));
    }

    @PutMapping("/users/{id}")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public AdminUserSummaryResponse updateUser(
            @PathVariable Long id,
            @Valid @RequestBody AdminUserUpdateRequest body,
            Authentication authentication
    ) {
        return rbacService.updateUser(id, body, authentication.getName());
    }

    @PatchMapping("/users/{id}/status")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public AdminUserSummaryResponse toggleUserStatus(
            @PathVariable Long id,
            @Valid @RequestBody ToggleUserStatusRequest body,
            Authentication authentication
    ) {
        return rbacService.toggleUserActive(id, Boolean.TRUE.equals(body.active()), authentication.getName());
    }

    @DeleteMapping("/users/{id}")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteUser(@PathVariable Long id, Authentication authentication) {
        rbacService.deleteUser(id, authentication.getName());
    }
}
