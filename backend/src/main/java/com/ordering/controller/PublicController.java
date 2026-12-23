package com.ordering.controller;

import com.ordering.dto.CreateOrderRequest;
import com.ordering.dto.PublicMenuResponse;
import com.ordering.model.DiningTable;
import com.ordering.model.Order;
import com.ordering.service.MenuService;
import com.ordering.service.OrderService;
import com.ordering.service.TableService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/public")
@Tag(name = "Public API", description = "顧客端免登入點餐與訂單查詢 API")
public class PublicController {

    private final MenuService menuService;
    private final TableService tableService;
    private final OrderService orderService;

    public PublicController(MenuService menuService, TableService tableService, OrderService orderService) {
        this.menuService = menuService;
        this.tableService = tableService;
        this.orderService = orderService;
    }

    @GetMapping("/tables")
    @Operation(summary = "取得所有可用餐桌清單（供桌號選擇器使用）")
    public List<DiningTable> listPublicTables() {
        return tableService.listAll();
    }

    @GetMapping("/tables/{tableCode}")
    @Operation(summary = "依桌號代碼查詢並驗證餐桌狀態")
    public DiningTable getTableByCode(@PathVariable String tableCode) {
        return tableService.getActiveByCode(tableCode);
    }

    @GetMapping("/menu")
    @Operation(summary = "取得上架中的餐點分類與品項清單")
    public PublicMenuResponse getPublicMenu() {
        return menuService.getPublicMenu();
    }

    @PostMapping("/orders")
    @Operation(summary = "送出顧客訂單（由後端重新驗證規格並計算單價與總金額）")
    public ResponseEntity<Order> createOrder(@Valid @RequestBody CreateOrderRequest request) {
        Order created = orderService.createOrder(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/orders/{orderNo}")
    @Operation(summary = "依訂單編號查詢即時出餐進度與明細")
    public Order getOrderStatus(@PathVariable String orderNo) {
        return orderService.getByOrderNo(orderNo);
    }
}
