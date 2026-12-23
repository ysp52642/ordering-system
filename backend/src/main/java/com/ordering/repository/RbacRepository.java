package com.ordering.repository;

import com.ordering.model.Permission;
import com.ordering.model.Role;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class RbacRepository {

    private final JdbcClient jdbcClient;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;

    public RbacRepository(JdbcClient jdbcClient, NamedParameterJdbcTemplate namedParameterJdbcTemplate) {
        this.jdbcClient = jdbcClient;
        this.namedParameterJdbcTemplate = namedParameterJdbcTemplate;
    }

    public List<Permission> findAllPermissions() {
        String sql = """
                SELECT id, code, name, module, description, sort_order
                FROM permissions
                ORDER BY sort_order ASC, id ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapPermission)
                .list();
    }

    public List<Long> findPermissionIdsByCodes(List<String> codes) {
        if (codes == null || codes.isEmpty()) {
            return List.of();
        }
        String sql = "SELECT id FROM permissions WHERE code IN (:codes)";
        return namedParameterJdbcTemplate.queryForList(
                sql,
                new MapSqlParameterSource("codes", codes),
                Long.class
        );
    }

    public List<String> findPermissionCodesByRoleCode(String roleCode) {
        String sql = """
                SELECT p.code
                FROM permissions p
                JOIN role_permissions rp ON rp.permission_id = p.id
                JOIN roles r ON r.id = rp.role_id
                WHERE r.code = :roleCode
                ORDER BY p.sort_order ASC, p.id ASC
                """;
        return jdbcClient.sql(sql)
                .param("roleCode", roleCode)
                .query(String.class)
                .list();
    }

    public List<Role> findAllRoles() {
        String sql = """
                SELECT id, code, name, description, is_system, created_at, updated_at
                FROM roles
                ORDER BY is_system DESC, id ASC
                """;
        List<RoleHeader> headers = jdbcClient.sql(sql).query(this::mapRoleHeader).list();
        if (headers.isEmpty()) {
            return List.of();
        }
        List<Long> roleIds = headers.stream().map(RoleHeader::id).toList();
        Map<Long, List<String>> permMap = findPermissionCodesByRoleIds(roleIds);
        return headers.stream()
                .map(h -> toRole(h, permMap.getOrDefault(h.id(), List.of())))
                .toList();
    }

    public Optional<Role> findRoleById(Long id) {
        String sql = """
                SELECT id, code, name, description, is_system, created_at, updated_at
                FROM roles
                WHERE id = :id
                """;
        Optional<RoleHeader> headerOpt = jdbcClient.sql(sql)
                .param("id", id)
                .query(this::mapRoleHeader)
                .optional();
        if (headerOpt.isEmpty()) {
            return Optional.empty();
        }
        RoleHeader header = headerOpt.get();
        List<String> perms = findPermissionCodesByRoleIds(List.of(header.id()))
                .getOrDefault(header.id(), List.of());
        return Optional.of(toRole(header, perms));
    }

    public boolean existsRoleByCode(String code) {
        String sql = "SELECT COUNT(1) FROM roles WHERE code = :code";
        Integer count = jdbcClient.sql(sql).param("code", code).query(Integer.class).single();
        return count != null && count > 0;
    }

    public Long insertRole(String code, String name, String description) {
        String sql = """
                INSERT INTO roles (code, name, description, is_system)
                VALUES (:code, :name, :description, FALSE)
                RETURNING id
                """;
        return jdbcClient.sql(sql)
                .param("code", code)
                .param("name", name)
                .param("description", description)
                .query(Long.class)
                .single();
    }

    public boolean updateRole(Long id, String name, String description) {
        String sql = """
                UPDATE roles
                SET name = :name,
                    description = :description,
                    updated_at = NOW()
                WHERE id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .param("name", name)
                .param("description", description)
                .update() > 0;
    }

    public void replaceRolePermissions(Long roleId, List<Long> permissionIds) {
        jdbcClient.sql("DELETE FROM role_permissions WHERE role_id = :roleId")
                .param("roleId", roleId)
                .update();

        if (permissionIds == null || permissionIds.isEmpty()) {
            return;
        }
        String insertSql = "INSERT INTO role_permissions (role_id, permission_id) VALUES (:roleId, :permissionId)";
        MapSqlParameterSource[] batch = permissionIds.stream()
                .map(pid -> new MapSqlParameterSource()
                        .addValue("roleId", roleId)
                        .addValue("permissionId", pid))
                .toArray(MapSqlParameterSource[]::new);
        namedParameterJdbcTemplate.batchUpdate(insertSql, batch);
    }

    public boolean deleteRoleById(Long id) {
        return jdbcClient.sql("DELETE FROM roles WHERE id = :id")
                .param("id", id)
                .update() > 0;
    }

    private Map<Long, List<String>> findPermissionCodesByRoleIds(List<Long> roleIds) {
        String sql = """
                SELECT rp.role_id, p.code
                FROM role_permissions rp
                JOIN permissions p ON p.id = rp.permission_id
                WHERE rp.role_id IN (:roleIds)
                ORDER BY p.sort_order ASC, p.id ASC
                """;
        Map<Long, List<String>> grouped = new LinkedHashMap<>();
        namedParameterJdbcTemplate.query(
                sql,
                new MapSqlParameterSource("roleIds", roleIds),
                rs -> {
                    long rid = rs.getLong("role_id");
                    grouped.computeIfAbsent(rid, k -> new ArrayList<>()).add(rs.getString("code"));
                }
        );
        return grouped;
    }

    private Permission mapPermission(ResultSet rs, int rowNum) throws SQLException {
        return new Permission(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("module"),
                rs.getString("description"),
                rs.getInt("sort_order")
        );
    }

    private RoleHeader mapRoleHeader(ResultSet rs, int rowNum) throws SQLException {
        return new RoleHeader(
                rs.getLong("id"),
                rs.getString("code"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBoolean("is_system"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private Role toRole(RoleHeader h, List<String> perms) {
        return new Role(
                h.id(),
                h.code(),
                h.name(),
                h.description(),
                h.system(),
                h.createdAt(),
                h.updatedAt(),
                perms
        );
    }

    private record RoleHeader(
            Long id,
            String code,
            String name,
            String description,
            boolean system,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
