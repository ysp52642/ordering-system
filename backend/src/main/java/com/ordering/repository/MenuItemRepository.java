package com.ordering.repository;

import com.ordering.model.MenuItem;
import com.ordering.model.OptionGroup;
import com.ordering.util.JsonbMapper;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

@Repository
public class MenuItemRepository {

    private static final TypeReference<List<OptionGroup>> OPTION_GROUP_LIST_TYPE = new TypeReference<>() {};

    private final JdbcClient jdbcClient;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final JsonbMapper jsonbMapper;

    public MenuItemRepository(
            JdbcClient jdbcClient,
            NamedParameterJdbcTemplate namedParameterJdbcTemplate,
            JsonbMapper jsonbMapper
    ) {
        this.jdbcClient = jdbcClient;
        this.namedParameterJdbcTemplate = namedParameterJdbcTemplate;
        this.jsonbMapper = jsonbMapper;
    }

    public List<MenuItem> findAllAvailable() {
        String sql = """
                SELECT mi.id, mi.category_id, mc.name AS category_name, mi.name, mi.description,
                       mi.base_price, mi.image_url, mi.options_schema, mi.is_available,
                       mi.sort_order, mi.created_at, mi.updated_at
                FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                WHERE mi.is_available = TRUE AND mc.active = TRUE
                ORDER BY mc.sort_order ASC, mi.sort_order ASC, mi.id ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapRow)
                .list();
    }

    public List<MenuItem> findAll() {
        String sql = """
                SELECT mi.id, mi.category_id, mc.name AS category_name, mi.name, mi.description,
                       mi.base_price, mi.image_url, mi.options_schema, mi.is_available,
                       mi.sort_order, mi.created_at, mi.updated_at
                FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                ORDER BY mc.sort_order ASC, mi.sort_order ASC, mi.id ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapRow)
                .list();
    }

    public Optional<MenuItem> findById(Long id) {
        String sql = """
                SELECT mi.id, mi.category_id, mc.name AS category_name, mi.name, mi.description,
                       mi.base_price, mi.image_url, mi.options_schema, mi.is_available,
                       mi.sort_order, mi.created_at, mi.updated_at
                FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                WHERE mi.id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    public List<MenuItem> findByIds(List<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return List.of();
        }
        String sql = """
                SELECT mi.id, mi.category_id, mc.name AS category_name, mi.name, mi.description,
                       mi.base_price, mi.image_url, mi.options_schema, mi.is_available,
                       mi.sort_order, mi.created_at, mi.updated_at
                FROM menu_items mi
                JOIN menu_categories mc ON mc.id = mi.category_id
                WHERE mi.id IN (:ids)
                """;
        MapSqlParameterSource params = new MapSqlParameterSource("ids", ids);
        return namedParameterJdbcTemplate.query(sql, params, this::mapRow);
    }

    public MenuItem insert(
            Long categoryId,
            String name,
            String description,
            BigDecimal basePrice,
            String imageUrl,
            List<OptionGroup> optionsSchema,
            boolean available,
            int sortOrder
    ) {
        PGobject optionsJsonb = jsonbMapper.toPgJsonb(optionsSchema == null ? List.of() : optionsSchema);
        String sql = """
                INSERT INTO menu_items (
                    category_id, name, description, base_price, image_url,
                    options_schema, is_available, sort_order
                )
                VALUES (
                    :categoryId, :name, :description, :basePrice, :imageUrl,
                    :optionsSchema, :available, :sortOrder
                )
                RETURNING id
                """;
        Long generatedId = jdbcClient.sql(sql)
                .param("categoryId", categoryId)
                .param("name", name)
                .param("description", description)
                .param("basePrice", basePrice)
                .param("imageUrl", imageUrl)
                .param("optionsSchema", optionsJsonb)
                .param("available", available)
                .param("sortOrder", sortOrder)
                .query(Long.class)
                .single();
        return findById(generatedId).orElseThrow();
    }

    public Optional<MenuItem> update(
            Long id,
            Long categoryId,
            String name,
            String description,
            BigDecimal basePrice,
            String imageUrl,
            List<OptionGroup> optionsSchema,
            boolean available,
            int sortOrder
    ) {
        PGobject optionsJsonb = jsonbMapper.toPgJsonb(optionsSchema == null ? List.of() : optionsSchema);
        String sql = """
                UPDATE menu_items
                SET category_id = :categoryId,
                    name = :name,
                    description = :description,
                    base_price = :basePrice,
                    image_url = :imageUrl,
                    options_schema = :optionsSchema,
                    is_available = :available,
                    sort_order = :sortOrder,
                    updated_at = NOW()
                WHERE id = :id
                """;
        int updated = jdbcClient.sql(sql)
                .param("id", id)
                .param("categoryId", categoryId)
                .param("name", name)
                .param("description", description)
                .param("basePrice", basePrice)
                .param("imageUrl", imageUrl)
                .param("optionsSchema", optionsJsonb)
                .param("available", available)
                .param("sortOrder", sortOrder)
                .update();
        if (updated == 0) {
            return Optional.empty();
        }
        return findById(id);
    }

    public Optional<MenuItem> updateAvailability(Long id, boolean available) {
        String sql = """
                UPDATE menu_items
                SET is_available = :available,
                    updated_at = NOW()
                WHERE id = :id
                """;
        int updated = jdbcClient.sql(sql)
                .param("id", id)
                .param("available", available)
                .update();
        if (updated == 0) {
            return Optional.empty();
        }
        return findById(id);
    }

    public boolean deleteById(Long id) {
        String sql = "DELETE FROM menu_items WHERE id = :id";
        return jdbcClient.sql(sql)
                .param("id", id)
                .update() > 0;
    }

    private MenuItem mapRow(ResultSet rs, int rowNum) throws SQLException {
        List<OptionGroup> optionsSchema = jsonbMapper.fromPgJsonb(
                rs.getObject("options_schema"),
                OPTION_GROUP_LIST_TYPE,
                Collections.emptyList()
        );
        return new MenuItem(
                rs.getLong("id"),
                rs.getLong("category_id"),
                rs.getString("category_name"),
                rs.getString("name"),
                rs.getString("description"),
                rs.getBigDecimal("base_price"),
                rs.getString("image_url"),
                optionsSchema,
                rs.getBoolean("is_available"),
                rs.getInt("sort_order"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }
}
