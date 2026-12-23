package com.ordering.repository;

import com.ordering.model.MenuCategory;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class MenuCategoryRepository {

    private final JdbcClient jdbcClient;

    public MenuCategoryRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<MenuCategory> findAllActive() {
        String sql = """
                SELECT id, name, sort_order, active, created_at
                FROM menu_categories
                WHERE active = TRUE
                ORDER BY sort_order ASC, id ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapRow)
                .list();
    }

    public List<MenuCategory> findAll() {
        String sql = """
                SELECT id, name, sort_order, active, created_at
                FROM menu_categories
                ORDER BY sort_order ASC, id ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapRow)
                .list();
    }

    public boolean existsById(Long id) {
        String sql = "SELECT COUNT(1) FROM menu_categories WHERE id = :id";
        Integer count = jdbcClient.sql(sql)
                .param("id", id)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    private MenuCategory mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new MenuCategory(
                rs.getLong("id"),
                rs.getString("name"),
                rs.getInt("sort_order"),
                rs.getBoolean("active"),
                rs.getObject("created_at", OffsetDateTime.class)
        );
    }
}
