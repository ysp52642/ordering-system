package com.ordering.service;

import com.ordering.config.BusinessException;
import com.ordering.config.ResourceNotFoundException;
import com.ordering.dto.MenuItemUpsertRequest;
import com.ordering.dto.PublicMenuResponse;
import com.ordering.model.MenuCategory;
import com.ordering.model.MenuItem;
import com.ordering.model.OptionGroup;
import com.ordering.repository.MenuCategoryRepository;
import com.ordering.repository.MenuItemRepository;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;

@Service
public class MenuService {

    private final MenuCategoryRepository categoryRepository;
    private final MenuItemRepository itemRepository;

    public MenuService(MenuCategoryRepository categoryRepository, MenuItemRepository itemRepository) {
        this.categoryRepository = categoryRepository;
        this.itemRepository = itemRepository;
    }

    public PublicMenuResponse getPublicMenu() {
        List<MenuCategory> categories = categoryRepository.findAllActive();
        List<MenuItem> items = itemRepository.findAllAvailable();
        return new PublicMenuResponse(categories, items);
    }

    public List<MenuCategory> listAllCategories() {
        return categoryRepository.findAll();
    }

    public List<MenuItem> listAllItems() {
        return itemRepository.findAll();
    }

    public MenuItem createItem(MenuItemUpsertRequest request) {
        validateCategoryAndOptions(request.categoryId(), request.optionsSchema());
        return itemRepository.insert(
                request.categoryId(),
                request.name().trim(),
                trimOrNull(request.description()),
                request.basePrice(),
                trimOrNull(request.imageUrl()),
                request.optionsSchema() == null ? List.of() : request.optionsSchema(),
                request.available() == null || request.available(),
                request.sortOrder() == null ? 0 : request.sortOrder()
        );
    }

    public MenuItem updateItem(Long id, MenuItemUpsertRequest request) {
        validateCategoryAndOptions(request.categoryId(), request.optionsSchema());
        return itemRepository.update(
                id,
                request.categoryId(),
                request.name().trim(),
                trimOrNull(request.description()),
                request.basePrice(),
                trimOrNull(request.imageUrl()),
                request.optionsSchema() == null ? List.of() : request.optionsSchema(),
                request.available() == null || request.available(),
                request.sortOrder() == null ? 0 : request.sortOrder()
        ).orElseThrow(() -> new ResourceNotFoundException("找不到餐點 ID：" + id));
    }

    public MenuItem toggleAvailability(Long id, boolean available) {
        return itemRepository.updateAvailability(id, available)
                .orElseThrow(() -> new ResourceNotFoundException("找不到餐點 ID：" + id));
    }

    public void deleteItem(Long id) {
        if (!itemRepository.deleteById(id)) {
            throw new ResourceNotFoundException("找不到餐點 ID：" + id);
        }
    }

    private void validateCategoryAndOptions(Long categoryId, List<OptionGroup> optionsSchema) {
        if (!categoryRepository.existsById(categoryId)) {
            throw new BusinessException("指定的餐點分類不存在：" + categoryId);
        }
        if (optionsSchema == null) {
            return;
        }
        Set<String> groupIds = new HashSet<>();
        for (OptionGroup group : optionsSchema) {
            if (!groupIds.add(group.groupId())) {
                throw new BusinessException("規格群組代碼重複：" + group.groupId());
            }
            Set<String> choiceIds = new HashSet<>();
            for (var choice : group.choices()) {
                if (!choiceIds.add(choice.choiceId())) {
                    throw new BusinessException("規格群組 [" + group.name() + "] 內選項代碼重複：" + choice.choiceId());
                }
            }
        }
    }

    private String trimOrNull(String input) {
        if (input == null) {
            return null;
        }
        String trimmed = input.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
