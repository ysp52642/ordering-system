package com.ordering.model;

import java.math.BigDecimal;
import java.util.List;

public record OrderItem(
        Long id,
        Long orderId,
        Long menuItemId,
        String itemName,
        BigDecimal basePrice,
        BigDecimal unitPrice,
        int quantity,
        BigDecimal subtotal,
        List<SelectedOption> selectedOptions,
        String itemNote
) {
}
