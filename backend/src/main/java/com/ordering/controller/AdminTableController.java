package com.ordering.controller;

import com.ordering.dto.DiningTableRequest;
import com.ordering.model.DiningTable;
import com.ordering.service.TableService;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin/tables")
@Tag(name = "Admin Table API", description = "餐桌資料與狀態管理")
public class AdminTableController {

    private final TableService tableService;

    public AdminTableController(TableService tableService) {
        this.tableService = tableService;
    }

    @GetMapping
    @PreAuthorize("hasAuthority('TABLE_VIEW')")
    public List<DiningTable> listTables() {
        return tableService.listAll();
    }

    @PostMapping
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    public ResponseEntity<DiningTable> addTable(@Valid @RequestBody DiningTableRequest payload) {
        DiningTable saved = tableService.create(payload);
        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    public DiningTable editTable(@PathVariable Long id, @Valid @RequestBody DiningTableRequest payload) {
        return tableService.update(id, payload);
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasAuthority('TABLE_MANAGE')")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteTable(@PathVariable Long id) {
        tableService.delete(id);
    }
}
