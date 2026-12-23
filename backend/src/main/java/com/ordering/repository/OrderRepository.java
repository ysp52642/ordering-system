package com.ordering.repository;

import com.ordering.model.Order;
import com.ordering.model.OrderItem;
import com.ordering.model.OrderStatus;
import com.ordering.model.SelectedOption;
import com.ordering.util.JsonbMapper;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.postgresql.util.PGobject;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.core.type.TypeReference;

@Repository
public class OrderRepository {

    private static final TypeReference<List<SelectedOption>> SELECTED_OPTION_LIST_TYPE = new TypeReference<>() {};

    private final JdbcClient jdbcClient;
    private final NamedParameterJdbcTemplate namedParameterJdbcTemplate;
    private final JsonbMapper jsonbMapper;

    public OrderRepository(
            JdbcClient jdbcClient,
            NamedParameterJdbcTemplate namedParameterJdbcTemplate,
            JsonbMapper jsonbMapper
    ) {
        this.jdbcClient = jdbcClient;
        this.namedParameterJdbcTemplate = namedParameterJdbcTemplate;
        this.jsonbMapper = jsonbMapper;
    }

    public Long insertOrder(
            String orderNo,
            Long tableId,
            String tableCode,
            OrderStatus status,
            BigDecimal totalAmount,
            String note
    ) {
        String sql = """
                INSERT INTO orders (order_no, table_id, table_code, status, total_amount, note)
                VALUES (:orderNo, :tableId, :tableCode, :status, :totalAmount, :note)
                RETURNING id
                """;
        return jdbcClient.sql(sql)
                .param("orderNo", orderNo)
                .param("tableId", tableId)
                .param("tableCode", tableCode)
                .param("status", status.name())
                .param("totalAmount", totalAmount)
                .param("note", note)
                .query(Long.class)
                .single();
    }

    public void batchInsertOrderItems(Long orderId, List<OrderItem> items) {
        String sql = """
                INSERT INTO order_items (
                    order_id, menu_item_id, item_name, base_price, unit_price,
                    quantity, subtotal, selected_options, item_note
                )
                VALUES (
                    :orderId, :menuItemId, :itemName, :basePrice, :unitPrice,
                    :quantity, :subtotal, :selectedOptions, :itemNote
                )
                """;
        MapSqlParameterSource[] batchParams = items.stream()
                .map(item -> {
                    PGobject selectedOptionsJsonb = jsonbMapper.toPgJsonb(
                            item.selectedOptions() == null ? List.of() : item.selectedOptions()
                    );
                    return new MapSqlParameterSource()
                            .addValue("orderId", orderId)
                            .addValue("menuItemId", item.menuItemId())
                            .addValue("itemName", item.itemName())
                            .addValue("basePrice", item.basePrice())
                            .addValue("unitPrice", item.unitPrice())
                            .addValue("quantity", item.quantity())
                            .addValue("subtotal", item.subtotal())
                            .addValue("selectedOptions", selectedOptionsJsonb)
                            .addValue("itemNote", item.itemNote());
                })
                .toArray(MapSqlParameterSource[]::new);

        namedParameterJdbcTemplate.batchUpdate(sql, batchParams);
    }

    public Optional<Order> findById(Long id) {
        String sql = """
                SELECT id, order_no, table_id, table_code, status, total_amount, note, created_at, updated_at
                FROM orders
                WHERE id = :id
                """;
        Optional<OrderHeader> headerOpt = jdbcClient.sql(sql)
                .param("id", id)
                .query(this::mapOrderHeader)
                .optional();
        if (headerOpt.isEmpty()) {
            return Optional.empty();
        }
        OrderHeader header = headerOpt.get();
        List<OrderItem> items = findItemsByOrderIds(List.of(header.id())).getOrDefault(header.id(), List.of());
        return Optional.of(toOrder(header, items));
    }

    public Optional<Order> findByOrderNo(String orderNo) {
        String sql = """
                SELECT id, order_no, table_id, table_code, status, total_amount, note, created_at, updated_at
                FROM orders
                WHERE order_no = :orderNo
                """;
        Optional<OrderHeader> headerOpt = jdbcClient.sql(sql)
                .param("orderNo", orderNo)
                .query(this::mapOrderHeader)
                .optional();
        if (headerOpt.isEmpty()) {
            return Optional.empty();
        }
        OrderHeader header = headerOpt.get();
        List<OrderItem> items = findItemsByOrderIds(List.of(header.id())).getOrDefault(header.id(), List.of());
        return Optional.of(toOrder(header, items));
    }

    public List<Order> findAll(OrderStatus statusFilter) {
        List<OrderHeader> headers;
        if (statusFilter != null) {
            String sql = """
                    SELECT id, order_no, table_id, table_code, status, total_amount, note, created_at, updated_at
                    FROM orders
                    WHERE status = :status
                    ORDER BY created_at ASC
                    """;
            headers = jdbcClient.sql(sql)
                    .param("status", statusFilter.name())
                    .query(this::mapOrderHeader)
                    .list();
        } else {
            String sql = """
                    SELECT id, order_no, table_id, table_code, status, total_amount, note, created_at, updated_at
                    FROM orders
                    ORDER BY created_at DESC
                    LIMIT 100
                    """;
            headers = jdbcClient.sql(sql)
                    .query(this::mapOrderHeader)
                    .list();
        }

        if (headers.isEmpty()) {
            return List.of();
        }
        List<Long> orderIds = headers.stream().map(OrderHeader::id).toList();
        Map<Long, List<OrderItem>> itemsByOrder = findItemsByOrderIds(orderIds);
        return headers.stream()
                .map(h -> toOrder(h, itemsByOrder.getOrDefault(h.id(), List.of())))
                .toList();
    }

    public boolean updateStatus(Long id, OrderStatus newStatus) {
        String sql = """
                UPDATE orders
                SET status = :status,
                    updated_at = NOW()
                WHERE id = :id
                """;
        return jdbcClient.sql(sql)
                .param("id", id)
                .param("status", newStatus.name())
                .update() > 0;
    }

    public boolean hasActiveOrdersForTable(Long tableId) {
        String sql = """
                SELECT COUNT(1)
                FROM orders
                WHERE table_id = :tableId
                  AND status IN ('PENDING', 'PREPARING', 'READY')
                """;
        Integer count = jdbcClient.sql(sql)
                .param("tableId", tableId)
                .query(Integer.class)
                .single();
        return count != null && count > 0;
    }

    private Map<Long, List<OrderItem>> findItemsByOrderIds(List<Long> orderIds) {
        if (orderIds.isEmpty()) {
            return Map.of();
        }
        String sql = """
                SELECT id, order_id, menu_item_id, item_name, base_price, unit_price,
                       quantity, subtotal, selected_options, item_note
                FROM order_items
                WHERE order_id IN (:orderIds)
                ORDER BY id ASC
                """;
        MapSqlParameterSource params = new MapSqlParameterSource("orderIds", orderIds);
        List<OrderItem> allItems = namedParameterJdbcTemplate.query(sql, params, this::mapOrderItem);
        Map<Long, List<OrderItem>> grouped = new LinkedHashMap<>();
        for (OrderItem item : allItems) {
            grouped.computeIfAbsent(item.orderId(), k -> new ArrayList<>()).add(item);
        }
        return grouped;
    }

    private OrderHeader mapOrderHeader(ResultSet rs, int rowNum) throws SQLException {
        return new OrderHeader(
                rs.getLong("id"),
                rs.getString("order_no"),
                rs.getLong("table_id"),
                rs.getString("table_code"),
                OrderStatus.valueOf(rs.getString("status")),
                rs.getBigDecimal("total_amount"),
                rs.getString("note"),
                rs.getObject("created_at", OffsetDateTime.class),
                rs.getObject("updated_at", OffsetDateTime.class)
        );
    }

    private OrderItem mapOrderItem(ResultSet rs, int rowNum) throws SQLException {
        List<SelectedOption> selectedOptions = jsonbMapper.fromPgJsonb(
                rs.getObject("selected_options"),
                SELECTED_OPTION_LIST_TYPE,
                Collections.emptyList()
        );
        return new OrderItem(
                rs.getLong("id"),
                rs.getLong("order_id"),
                rs.getObject("menu_item_id", Long.class),
                rs.getString("item_name"),
                rs.getBigDecimal("base_price"),
                rs.getBigDecimal("unit_price"),
                rs.getInt("quantity"),
                rs.getBigDecimal("subtotal"),
                selectedOptions,
                rs.getString("item_note")
        );
    }

    private Order toOrder(OrderHeader h, List<OrderItem> items) {
        return new Order(
                h.id(),
                h.orderNo(),
                h.tableId(),
                h.tableCode(),
                h.status(),
                h.totalAmount(),
                h.note(),
                h.createdAt(),
                h.updatedAt(),
                items
        );
    }

    private record OrderHeader(
            Long id,
            String orderNo,
            Long tableId,
            String tableCode,
            OrderStatus status,
            BigDecimal totalAmount,
            String note,
            OffsetDateTime createdAt,
            OffsetDateTime updatedAt
    ) {
    }
}
