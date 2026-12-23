package com.ordering.repository;

import com.ordering.model.DiningTable;
import com.ordering.model.TableStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class DiningTableRepository {

    private final JdbcClient jdbcClient;

    public DiningTableRepository(JdbcClient jdbcClient) {
        this.jdbcClient = jdbcClient;
    }

    public List<DiningTable> findAll() {
        String sql = """
                SELECT id, table_code, table_name, capacity, status, qr_token, created_at, updated_at
                FROM dining_tables
                ORDER BY table_code ASC
                """;
        return jdbcClient.sql(sql)
                .query(this::mapRow)
                .list();
    }

    public Optional<DiningTable> findById(Long id) {
        String sql = """
                SELECT id, table_code, table_name, capacity, status, qr_token, created_at, updated_at
                FROM dining_tables
                WHERE id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .query(this::mapRow)
                .optional();
    }

    public Optional<DiningTable> findByTableCode(String tableCode) {
        String sql = """
                SELECT id, table_code, table_name, capacity, status, qr_token, created_at, updated_at
                FROM dining_tables
                WHERE UPPER(table_code) = UPPER(:tableCode)
                """;
        return jdbcClient.sql(sql)
                .param("tableCode", tableCode)
                .query(this::mapRow)
                .optional();
    }

    public DiningTable insert(String tableCode, String tableName, int capacity, TableStatus status, String qrToken) {
        String sql = """
                INSERT INTO dining_tables (table_code, table_name, capacity, status, qr_token)
                VALUES (:tableCode, :tableName, :capacity, :status, :qrToken)
                RETURNING id, table_code, table_name, capacity, status, qr_token, created_at, updated_at
                """;
        return jdbcClient.sql(sql)
                .param("tableCode", tableCode)
                .param("tableName", tableName)
                .param("capacity", capacity)
                .param("status", status.name())
                .param("qrToken", qrToken)
                .query(this::mapRow)
                .single();
    }

    public Optional<DiningTable> update(Long id, String tableCode, String tableName, int capacity, TableStatus status) {
        String sql = """
                UPDATE dining_tables
                SET table_code = :tableCode,
                    table_name = :tableName,
                    capacity = :capacity,
                    status = :status,
                    updated_at = NOW()
                WHERE id = :id
                RETURNING id, table_code, table_name, capacity, status, qr_token, created_at, updated_at
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .param("tableCode", tableCode)
                .param("tableName", tableName)
                .param("capacity", capacity)
                .param("status", status.name())
                .query(this::mapRow)
                .optional();
    }

    public boolean updateStatus(Long id, TableStatus status) {
        String sql = """
                UPDATE dining_tables
                SET status = :status,
                    updated_at = NOW()
                WHERE id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .param("status", status.name())
                .update() > 0;
    }

    public boolean deleteById(Long id) {
        String sql = "DELETE FROM dining_tables WHERE id = :id";
        return jdbcClient.sql(sql)
                .param("id", id)
                .update() > 0;
    }

    private DiningTable mapRow(ResultSet rs, int rowNum) throws SQLException {
        return new DiningTable(
                rs.getLong("id"),
                rs.getString("table_code"),
                rs.getString("table_name"),
                rs.getInt("capacity"),
                TableStatus.valueOf(rs.getString("status")),
                rs.getString("qr_token"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }
}
