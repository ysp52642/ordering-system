package com.ordering.repository;

import com.ordering.model.AdminUser;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class AdminUserRepository {

    private final JdbcClient jdbcClient;

    public AdminUserRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<AdminUser> findAll() {
        String sql = """
                SELECT u.id, u.username, u.password_hash, u.display_name, u.role,
                       COALESCE(r.name, u.role) AS role_name, u.active, u.created_at, u.updated_at
                FROM admin_users u
                LEFT JOIN roles r ON r.code = u.role
                ORDER BY u.id ASC
                """;
        return jdbcClient.sql(sql).query(this::mapRow).list();
    }

    public Optional<AdminUser> findById(Long id) {
        String sql = """
                SELECT u.id, u.username, u.password_hash, u.display_name, u.role,
                       COALESCE(r.name, u.role) AS role_name, u.active, u.created_at, u.updated_at
                FROM admin_users u
                LEFT JOIN roles r ON r.code = u.role
                WHERE u.id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    public Optional<AdminUser> findByUsername(String username) {
        String sql = """
                SELECT u.id, u.username, u.password_hash, u.display_name, u.role,
                       COALESCE(r.name, u.role) AS role_name, u.active, u.created_at, u.updated_at
                FROM admin_users u
                LEFT JOIN roles r ON r.code = u.role
                WHERE u.username = :username
                """;
        return jdbcClient.sql(sql)
                .param("username", username)
                .query(this::mapRow)
                .optional();
    }

    public AdminUser insert(String username, String passwordHash, String displayName, String role, boolean active) {
        String sql = """
                INSERT INTO admin_users (username, password_hash, display_name, role, active)
                VALUES (:username, :passwordHash, :displayName, :role, :active)
                RETURNING id
                """;
        Long generatedId = jdbcClient.sql(sql)
                .param("username", username)
                .param("passwordHash", passwordHash)
                .param("displayName", displayName)
                .param("role", role)
                .param("active", active)
                .query(Long.class)
                .single();
        return findById(generatedId).orElseThrow();
    }

    public Optional<AdminUser> update(
            Long id,
            String displayName,
            String role,
            boolean active,
            String newPasswordHashOrNull
    ) {
        int updated;
        if (newPasswordHashOrNull != null) {
            String sql = """
                    UPDATE admin_users
                    SET display_name = :displayName,
                        role = :role,
                        active = :active,
                        password_hash = :passwordHash,
                        updated_at = NOW()
                    WHERE id = :id
                    """;
            updated = jdbcClient.sql(sql)
                    .param("id", id)
                    .param("displayName", displayName)
                    .param("role", role)
                    .param("active", active)
                    .param("passwordHash", newPasswordHashOrNull)
                    .update();
        } else {
            String sql = """
                    UPDATE admin_users
                    SET display_name = :displayName,
                        role = :role,
                        active = :active,
                        updated_at = NOW()
                    WHERE id = :id
                    """;
            updated = jdbcClient.sql(sql)
                    .param("id", id)
                    .param("displayName", displayName)
                    .param("role", role)
                    .param("active", active)
                    .update();
        }
        if (updated == 0) {
            return Optional.empty();
        }
        return findById(id);
    }

    public Optional<AdminUser> updateActive(Long id, boolean active) {
        String sql = """
                UPDATE admin_users
                SET active = :active,
                    updated_at = NOW()
                WHERE id = :id
                """;
        int updated = jdbcClient.sql(sql)
                .param("id", id)
                .param("active", active)
                .update();
        if (updated == 0) {
            return Optional.empty();
        }
        return findById(id);
    }

    public boolean deleteById(Long id) {
        return jdbcClient.sql("DELETE FROM admin_users WHERE id = :id")
                .param("id", id)
                .update() > 0;
    }

    public int countByRole(String roleCode) {
        Integer count = jdbcClient.sql("SELECT COUNT(1) FROM admin_users WHERE role = :roleCode")
                .param("roleCode", roleCode)
                .query(Integer.class)
                .single();
        return count == null ? 0 : count;
    }

    private AdminUser mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new AdminUser(
                rs.getLong("id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("display_name"),
                rs.getString("role"),
                rs.getString("role_name"),
                rs.getBoolean("active"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }
}
