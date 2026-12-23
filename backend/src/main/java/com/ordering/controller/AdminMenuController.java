package com.ordering.controller;

import com.ordering.dto.MenuItemUpsertRequest;
import com.ordering.dto.ToggleAvailabilityRequest;
import com.ordering.model.MenuCategory;
import com.ordering.model.MenuItem;
import com.ordering.service.MenuService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/menu")
@Tag(name = "Admin Menu API", description = "後台菜單與動態規格管理")
public class AdminMenuController {

    private final MenuService menuService;

    public AdminMenuController(MenuService menuService) {
        this.menuService = menuService;
    }

    @GetMapping("/categories")
    @PreAuthorize("hasAuthority('MENU_VIEW')")
    public List<MenuCategory> categories() {
        return menuService.listAllCategories();
    }

    @GetMapping("/items")
    @PreAuthorize("hasAuthority('MENU_VIEW')")
    public List<MenuItem> items() {
        return menuService.listAllItems();
    }

    @PostMapping("/items")
    @PreAuthorize("hasAuthority('MENU_MANAGE')")
    public ResponseEntity<MenuItem> create(@Valid @RequestBody MenuItemUpsertRequest body) {
        return ResponseEntity.status(HttpStatus.CREATED).body(menuService.createItem(body));
    }

    @PutMapping("/items/{id}")
    @PreAuthorize("hasAuthority('MENU_MANAGE')")
    public MenuItem update(@PathVariable Long id, @Valid @RequestBody MenuItemUpsertRequest body) {
        return menuService.updateItem(id, body);
    }

    @PatchMapping("/items/{id}/availability")
    @PreAuthorize("hasAuthority('MENU_MANAGE')")
    public MenuItem setAvailability(
            @PathVariable Long id,
            @Valid @RequestBody ToggleAvailabilityRequest body
    ) {
        return menuService.toggleAvailability(id, Boolean.TRUE.equals(body.available()));
    }

    @DeleteMapping("/items/{id}")
    @PreAuthorize("hasAuthority('MENU_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@PathVariable Long id) {
        menuService.deleteItem(id);
    }
}
