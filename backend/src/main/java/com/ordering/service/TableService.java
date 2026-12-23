package com.ordering.service;

import com.ordering.config.BusinessException;
import com.ordering.config.ResourceNotFoundException;
import com.ordering.dto.DiningTableRequest;
import com.ordering.model.DiningTable;
import com.ordering.model.TableStatus;
import com.ordering.repository.DiningTableRepository;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class TableService {

    private final DiningTableRepository diningTableRepository;

    public TableService(DiningTableRepository diningTableRepository) {
        this.diningTableRepository = diningTableRepository;
    }

    public List<DiningTable> listAll() {
        return diningTableRepository.findAll();
    }

    public DiningTable getActiveByCode(String tableCode) {
        DiningTable table = diningTableRepository.findByTableCode(tableCode.trim())
                .orElseThrow(() -> new ResourceNotFoundException("找不到桌號：" + tableCode));
        if (table.status() == TableStatus.INACTIVE) {
            throw new BusinessException("餐桌 " + table.tableCode() + " 目前暫停使用");
        }
        return table;
    }

    public DiningTable create(DiningTableRequest request) {
        String code = request.tableCode().trim().toUpperCase(Locale.ROOT);
        TableStatus status = request.status() == null ? TableStatus.AVAILABLE : request.status();
        String qrToken = "qr-" + code.toLowerCase(Locale.ROOT) + "-" + UUID.randomUUID().toString().substring(0, 8);
        return diningTableRepository.insert(code, request.tableName().trim(), request.capacity(), status, qrToken);
    }

    public DiningTable update(Long id, DiningTableRequest request) {
        String code = request.tableCode().trim().toUpperCase(Locale.ROOT);
        TableStatus status = request.status() == null ? TableStatus.AVAILABLE : request.status();
        return diningTableRepository.update(id, code, request.tableName().trim(), request.capacity(), status)
                .orElseThrow(() -> new ResourceNotFoundException("找不到餐桌 ID：" + id));
    }

    public void delete(Long id) {
        if (!diningTableRepository.deleteById(id)) {
            throw new ResourceNotFoundException("找不到餐桌 ID：" + id);
        }
    }
}
