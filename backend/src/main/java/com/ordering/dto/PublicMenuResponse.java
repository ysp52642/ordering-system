package com.ordering.dto;

import com.ordering.model.MenuCategory;
import com.ordering.model.MenuItem;
import java.util.List;

public record PublicMenuResponse(
        List<MenuCategory> categories,
        List<MenuItem> items
) {
}
