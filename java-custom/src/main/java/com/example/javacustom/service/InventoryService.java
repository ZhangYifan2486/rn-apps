package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.javacustom.dto.InventoryDto;
import com.example.javacustom.entity.BizInventory;
import com.example.javacustom.entity.BizInventoryLog;
import com.example.javacustom.entity.BizProduct;
import com.example.javacustom.mapper.BizInventoryLogMapper;
import com.example.javacustom.mapper.BizInventoryMapper;
import com.example.javacustom.mapper.BizProductMapper;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 库存管理服务：库存记录增删改查、库存增加 / 扣减以及出入库流水记录。
 */
@Service
@RequiredArgsConstructor
public class InventoryService {

    private static final int MAX_QUANTITY = 100_000_000;
    private static final int MAX_LOG_RESULTS = 500;

    private final BizInventoryMapper inventoryMapper;
    private final BizProductMapper productMapper;
    private final BizInventoryLogMapper inventoryLogMapper;

    public List<BizInventory> list(String keyword, String warehouse) {
        LambdaQueryWrapper<BizInventory> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(BizInventory::getSku, kw)
                    .or().like(BizInventory::getProductName, kw)
                    .or().like(BizInventory::getSpec, kw)
                    .or().like(BizInventory::getColor, kw)
                    .or().like(BizInventory::getSize, kw)
                    .or().like(BizInventory::getWarehouse, kw));
        }
        if (StringUtils.hasText(warehouse)) {
            wrapper.eq(BizInventory::getWarehouse, warehouse.trim());
        }
        wrapper.orderByDesc(BizInventory::getUpdatedAt).orderByDesc(BizInventory::getId);
        return inventoryMapper.selectList(wrapper);
    }

    public BizInventory findById(Long id) {
        BizInventory inventory = id == null ? null : inventoryMapper.selectById(id);
        if (inventory == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "库存记录不存在");
        }
        return inventory;
    }

    public List<BizInventoryLog> logs(Long inventoryId, String keyword, String changeType) {
        LambdaQueryWrapper<BizInventoryLog> wrapper = new LambdaQueryWrapper<>();
        if (inventoryId != null) {
            wrapper.eq(BizInventoryLog::getInventoryId, inventoryId);
        }
        if (StringUtils.hasText(changeType)) {
            String type = changeType.trim().toUpperCase();
            if (!"INCREASE".equals(type) && !"DECREASE".equals(type)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                        "无效的流水类型：" + changeType + "，可选 INCREASE / DECREASE");
            }
            wrapper.eq(BizInventoryLog::getChangeType, type);
        }
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(BizInventoryLog::getSku, kw)
                    .or().like(BizInventoryLog::getProductName, kw)
                    .or().like(BizInventoryLog::getWarehouse, kw)
                    .or().like(BizInventoryLog::getOperator, kw)
                    .or().like(BizInventoryLog::getRemark, kw));
        }
        wrapper.orderByDesc(BizInventoryLog::getCreatedAt).orderByDesc(BizInventoryLog::getId);
        List<BizInventoryLog> logs = inventoryLogMapper.selectList(wrapper);
        return logs.size() > MAX_LOG_RESULTS
                ? new ArrayList<>(logs.subList(0, MAX_LOG_RESULTS))
                : logs;
    }

    @Transactional
    public BizInventory create(InventoryDto dto) {
        String sku = dto.getSku().trim();
        String warehouse = dto.getWarehouse().trim();
        ensureUnique(sku, warehouse, null);

        LocalDateTime now = LocalDateTime.now();
        BizInventory inventory = new BizInventory();
        inventory.setSku(sku);
        inventory.setProductName(dto.getProductName().trim());
        inventory.setSpec(trimToNull(dto.getSpec()));
        inventory.setColor(trimToNull(dto.getColor()));
        inventory.setSize(trimToNull(dto.getSize()));
        inventory.setWarehouse(warehouse);
        inventory.setWarehouseLocation(trimToNull(dto.getWarehouseLocation()));
        inventory.setWarehouseKeeper(trimToNull(dto.getWarehouseKeeper()));
        inventory.setQuantity(dto.getQuantity());
        inventory.setRemark(trimToNull(dto.getRemark()));
        inventory.setCreatedAt(now);
        inventory.setUpdatedAt(now);
        try {
            inventoryMapper.insert(inventory);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "同一仓库下该 SKU 已存在库存记录");
        }
        return findById(inventory.getId());
    }

    @Transactional
    public BizInventory update(Long id, InventoryDto dto, String operator) {
        BizInventory existing = findById(id);
        int beforeQuantity = existing.getQuantity() == null ? 0 : existing.getQuantity();
        String sku = dto.getSku().trim();
        String warehouse = dto.getWarehouse().trim();
        ensureUnique(sku, warehouse, id);

        try {
            inventoryMapper.update(null, new LambdaUpdateWrapper<BizInventory>()
                    .eq(BizInventory::getId, id)
                    .set(BizInventory::getSku, sku)
                    .set(BizInventory::getProductName, dto.getProductName().trim())
                    .set(BizInventory::getSpec, trimToNull(dto.getSpec()))
                    .set(BizInventory::getColor, trimToNull(dto.getColor()))
                    .set(BizInventory::getSize, trimToNull(dto.getSize()))
                    .set(BizInventory::getWarehouse, warehouse)
                    .set(BizInventory::getWarehouseLocation, trimToNull(dto.getWarehouseLocation()))
                    .set(BizInventory::getWarehouseKeeper, trimToNull(dto.getWarehouseKeeper()))
                    .set(BizInventory::getQuantity, dto.getQuantity())
                    .set(BizInventory::getRemark, trimToNull(dto.getRemark()))
                    .set(BizInventory::getUpdatedAt, LocalDateTime.now()));
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "同一仓库下该 SKU 已存在库存记录");
        }
        BizInventory updated = findById(id);
        int afterQuantity = updated.getQuantity() == null ? 0 : updated.getQuantity();
        if (afterQuantity != beforeQuantity) {
            writeLog(updated, beforeQuantity, afterQuantity, "编辑库存数量", operator);
        }
        return updated;
    }

    /**
     * 增加或扣减库存：delta 为正表示增加，为负表示扣减，扣减后库存不能小于 0；每次变动写入出入库流水。
     */
    @Transactional
    public BizInventory adjust(Long id, Integer delta, String remark, String operator) {
        if (delta == null || delta == 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "调整数量不能为 0");
        }
        BizInventory inventory = findById(id);
        int current = inventory.getQuantity() == null ? 0 : inventory.getQuantity();
        long next = (long) current + delta;
        if (next < 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "库存不足，当前库存为 " + current + "，无法扣减 " + Math.abs(delta));
        }
        if (next > MAX_QUANTITY) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "调整后库存数量过大");
        }
        inventoryMapper.update(null, new LambdaUpdateWrapper<BizInventory>()
                .eq(BizInventory::getId, id)
                .set(BizInventory::getQuantity, (int) next)
                .set(BizInventory::getUpdatedAt, LocalDateTime.now()));
        BizInventory updated = findById(id);
        writeLog(updated, current, (int) next, remark, operator);
        return updated;
    }

    @Transactional
    public void delete(Long id) {
        findById(id);
        long boundProducts = productMapper.selectCount(new LambdaQueryWrapper<BizProduct>()
                .eq(BizProduct::getInventoryId, id));
        if (boundProducts > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "该库存仍被 " + boundProducts + " 个商品绑定，请先解除商品绑定后再删除");
        }
        if (inventoryMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "库存记录不存在");
        }
    }

    private void writeLog(BizInventory info,
                          int beforeQuantity,
                          int afterQuantity,
                          String remark,
                          String operator) {
        if (beforeQuantity == afterQuantity) {
            return;
        }
        BizInventoryLog log = new BizInventoryLog();
        log.setInventoryId(info.getId());
        log.setSku(info.getSku());
        log.setProductName(info.getProductName());
        log.setSpec(info.getSpec());
        log.setColor(info.getColor());
        log.setSize(info.getSize());
        log.setWarehouse(info.getWarehouse());
        log.setWarehouseLocation(info.getWarehouseLocation());
        log.setChangeType(afterQuantity > beforeQuantity ? "INCREASE" : "DECREASE");
        log.setQuantity(Math.abs(afterQuantity - beforeQuantity));
        log.setBeforeQuantity(beforeQuantity);
        log.setAfterQuantity(afterQuantity);
        log.setOperator(StringUtils.hasText(operator) ? operator.trim() : "system");
        log.setRemark(trimToNull(remark));
        log.setCreatedAt(LocalDateTime.now());
        inventoryLogMapper.insert(log);
    }

    private void ensureUnique(String sku, String warehouse, Long excludeId) {
        LambdaQueryWrapper<BizInventory> wrapper = new LambdaQueryWrapper<BizInventory>()
                .eq(BizInventory::getSku, sku)
                .eq(BizInventory::getWarehouse, warehouse)
                .ne(excludeId != null, BizInventory::getId, excludeId);
        if (inventoryMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "仓库「" + warehouse + "」下已存在 SKU 为「" + sku + "」的库存记录");
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
