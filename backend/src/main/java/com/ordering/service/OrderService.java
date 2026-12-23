package com.ordering.service;

import com.ordering.config.BusinessException;
import com.ordering.config.ResourceNotFoundException;
import com.ordering.dto.CreateOrderItemRequest;
import com.ordering.dto.CreateOrderRequest;
import com.ordering.dto.SelectedOptionRequest;
import com.ordering.model.DiningTable;
import com.ordering.model.MenuItem;
import com.ordering.model.OptionChoice;
import com.ordering.model.OptionGroup;
import com.ordering.model.Order;
import com.ordering.model.OrderItem;
import com.ordering.model.OrderStatus;
import com.ordering.model.SelectedOption;
import com.ordering.model.TableStatus;
import com.ordering.repository.DiningTableRepository;
import com.ordering.repository.MenuItemRepository;
import com.ordering.repository.OrderRepository;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final DateTimeFormatter ORDER_NO_FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmss");
    private static final SecureRandom RANDOM = new SecureRandom();

    private final OrderRepository orderRepository;
    private final MenuItemRepository menuItemRepository;
    private final DiningTableRepository diningTableRepository;

    public OrderService(
            OrderRepository orderRepository,
            MenuItemRepository menuItemRepository,
            DiningTableRepository diningTableRepository
    ) {
        this.orderRepository = orderRepository;
        this.menuItemRepository = menuItemRepository;
        this.diningTableRepository = diningTableRepository;
    }

    @Transactional
    public Order createOrder(CreateOrderRequest request) {
        DiningTable table = diningTableRepository.findByTableCode(request.tableCode().trim())
                .orElseThrow(() -> new ResourceNotFoundException("找不到桌號：" + request.tableCode()));
        if (table.status() == TableStatus.INACTIVE) {
            throw new BusinessException("餐桌 " + table.tableCode() + " 目前未開放點餐");
        }

        List<Long> menuIds = request.items().stream()
                .map(CreateOrderItemRequest::menuItemId)
                .distinct()
                .toList();
        Map<Long, MenuItem> menuMap = menuItemRepository.findByIds(menuIds).stream()
                .collect(Collectors.toMap(MenuItem::id, Function.identity()));

        List<OrderItem> calculatedItems = new ArrayList<>();
        BigDecimal totalAmount = BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);

        for (CreateOrderItemRequest itemReq : request.items()) {
            MenuItem menuItem = menuMap.get(itemReq.menuItemId());
            if (menuItem == null) {
                throw new ResourceNotFoundException("找不到餐點 ID：" + itemReq.menuItemId());
            }
            if (!menuItem.available()) {
                throw new BusinessException("餐點「" + menuItem.name() + "」目前已停售或下架");
            }

            List<SelectedOption> resolvedOptions = validateAndResolveOptions(menuItem, itemReq.selectedOptions());
            BigDecimal optionDeltaSum = resolvedOptions.stream()
                    .map(SelectedOption::priceDelta)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);

            BigDecimal basePrice = menuItem.basePrice().setScale(2, RoundingMode.HALF_UP);
            BigDecimal unitPrice = basePrice.add(optionDeltaSum).setScale(2, RoundingMode.HALF_UP);
            BigDecimal subtotal = unitPrice.multiply(BigDecimal.valueOf(itemReq.quantity()))
                    .setScale(2, RoundingMode.HALF_UP);

            totalAmount = totalAmount.add(subtotal).setScale(2, RoundingMode.HALF_UP);

            String itemNote = itemReq.itemNote() == null || itemReq.itemNote().isBlank()
                    ? null
                    : itemReq.itemNote().trim();

            calculatedItems.add(new OrderItem(
                    null,
                    null,
                    menuItem.id(),
                    menuItem.name(),
                    basePrice,
                    unitPrice,
                    itemReq.quantity(),
                    subtotal,
                    resolvedOptions,
                    itemNote
            ));
        }

        String orderNo = generateOrderNo();
        String orderNote = request.note() == null || request.note().isBlank() ? null : request.note().trim();

        Long orderId = orderRepository.insertOrder(
                orderNo,
                table.id(),
                table.tableCode(),
                OrderStatus.PENDING,
                totalAmount,
                orderNote
        );
        orderRepository.batchInsertOrderItems(orderId, calculatedItems);

        if (table.status() == TableStatus.AVAILABLE) {
            diningTableRepository.updateStatus(table.id(), TableStatus.OCCUPIED);
        }

        return orderRepository.findById(orderId)
                .orElseThrow(() -> new IllegalStateException("訂單建立後讀取失敗：" + orderId));
    }

    public Order getByOrderNo(String orderNo) {
        return orderRepository.findByOrderNo(orderNo.trim())
                .orElseThrow(() -> new ResourceNotFoundException("找不到訂單編號：" + orderNo));
    }

    public List<Order> listOrders(OrderStatus statusFilter) {
        return orderRepository.findAll(statusFilter);
    }

    @Transactional
    public Order updateStatus(Long orderId, OrderStatus targetStatus) {
        Order current = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("找不到訂單 ID：" + orderId));

        validateStatusTransition(current.status(), targetStatus);
        orderRepository.updateStatus(orderId, targetStatus);

        if ((targetStatus == OrderStatus.COMPLETED || targetStatus == OrderStatus.CANCELLED)
                && !orderRepository.hasActiveOrdersForTable(current.tableId())) {
            diningTableRepository.findById(current.tableId()).ifPresent(table -> {
                if (table.status() == TableStatus.OCCUPIED) {
                    diningTableRepository.updateStatus(table.id(), TableStatus.AVAILABLE);
                }
            });
        }

        return orderRepository.findById(orderId).orElseThrow();
    }

    List<SelectedOption> validateAndResolveOptions(
            MenuItem menuItem,
            List<SelectedOptionRequest> requestedOptions
    ) {
        List<OptionGroup> schema = menuItem.optionsSchema() == null ? List.of() : menuItem.optionsSchema();
        Map<String, OptionGroup> groupMap = new LinkedHashMap<>();
        for (OptionGroup g : schema) {
            groupMap.put(g.groupId(), g);
        }

        List<SelectedOptionRequest> safeRequests = requestedOptions == null ? List.of() : requestedOptions;
        Map<String, List<SelectedOption>> chosenByGroup = new HashMap<>();
        Set<String> dedupPairs = new HashSet<>();

        for (SelectedOptionRequest req : safeRequests) {
            OptionGroup group = groupMap.get(req.groupId());
            if (group == null) {
                throw new BusinessException("餐點「" + menuItem.name() + "」不存在規格群組：" + req.groupId());
            }
            String pairKey = req.groupId() + "::" + req.choiceId();
            if (!dedupPairs.add(pairKey)) {
                throw new BusinessException("餐點「" + menuItem.name() + "」重複選擇相同規格選項：" + req.choiceId());
            }
            OptionChoice matchedChoice = group.choices().stream()
                    .filter(c -> c.choiceId().equals(req.choiceId()))
                    .findFirst()
                    .orElseThrow(() -> new BusinessException(
                            "餐點「" + menuItem.name() + "」規格「" + group.name() + "」無此選項：" + req.choiceId()
                    ));
            SelectedOption resolved = new SelectedOption(
                    group.groupId(),
                    group.name(),
                    matchedChoice.choiceId(),
                    matchedChoice.name(),
                    matchedChoice.priceDelta().setScale(2, RoundingMode.HALF_UP)
            );
            chosenByGroup.computeIfAbsent(group.groupId(), k -> new ArrayList<>()).add(resolved);
        }

        List<SelectedOption> orderedResult = new ArrayList<>();
        for (OptionGroup group : schema) {
            List<SelectedOption> selectedInGroup = chosenByGroup.getOrDefault(group.groupId(), List.of());
            if (group.required() && selectedInGroup.isEmpty()) {
                throw new BusinessException("餐點「" + menuItem.name() + "」必須選擇「" + group.name() + "」");
            }
            if ("SINGLE".equalsIgnoreCase(group.type()) && selectedInGroup.size() > 1) {
                throw new BusinessException("餐點「" + menuItem.name() + "」的「" + group.name() + "」僅限單選");
            }
            orderedResult.addAll(selectedInGroup);
        }
        return orderedResult;
    }

    private void validateStatusTransition(OrderStatus from, OrderStatus to) {
        if (from == to) {
            return;
        }
        if (from == OrderStatus.COMPLETED || from == OrderStatus.CANCELLED) {
            throw new BusinessException("已結案或已取消的訂單不可再變更狀態");
        }
    }

    private String generateOrderNo() {
        int suffix = 1000 + RANDOM.nextInt(9000);
        return "ORD-" + LocalDateTime.now().format(ORDER_NO_FMT) + "-" + suffix;
    }
}
