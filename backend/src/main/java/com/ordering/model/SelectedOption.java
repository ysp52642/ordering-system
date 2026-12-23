package com.ordering.model;

import java.math.BigDecimal;

public record SelectedOption(
        String groupId,
        String groupName,
        String choiceId,
        String choiceName,
        BigDecimal priceDelta
) {
}
