package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.example.javacustom.dto.ProductDto;
import com.example.javacustom.entity.BizInventory;
import com.example.javacustom.entity.BizProduct;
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
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 商品管理服务：商品增删改查以及绑定库存信息回填。
 */
@Service
@RequiredArgsConstructor
public class ProductService {

    private final BizProductMapper productMapper;
    private final BizInventoryMapper inventoryMapper;

    public List<BizProduct> list(String keyword) {
        LambdaQueryWrapper<BizProduct> wrapper = new LambdaQueryWrapper<>();
        if (StringUtils.hasText(keyword)) {
            String kw = keyword.trim();
            wrapper.and(w -> w.like(BizProduct::getSku, kw)
                    .or().like(BizProduct::getName, kw)
                    .or().like(BizProduct::getRemark, kw));
        }
        wrapper.orderByDesc(BizProduct::getUpdatedAt).orderByDesc(BizProduct::getId);
        List<BizProduct> products = productMapper.selectList(wrapper);
        enrichInventory(products);
        return products;
    }

    public BizProduct findById(Long id) {
        BizProduct product = id == null ? null : productMapper.selectById(id);
        if (product == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "商品不存在");
        }
        enrichInventory(List.of(product));
        return product;
    }

    @Transactional
    public BizProduct create(ProductDto dto) {
        String sku = dto.getSku().trim();
        ensureSkuUnique(sku, null);
        validateInventory(dto.getInventoryId());

        LocalDateTime now = LocalDateTime.now();
        BizProduct product = new BizProduct();
        product.setSku(sku);
        product.setName(dto.getName().trim());
        product.setMainImage(trimToNull(dto.getMainImage()));
        product.setFrontUrl(trimToNull(dto.getFrontUrl()));
        product.setBackUrl(trimToNull(dto.getBackUrl()));
        product.setInventoryId(dto.getInventoryId());
        product.setRemark(trimToNull(dto.getRemark()));
        product.setCreatedAt(now);
        product.setUpdatedAt(now);
        try {
            productMapper.insert(product);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "SKU 为「" + sku + "」的商品已存在");
        }
        return findById(product.getId());
    }

    @Transactional
    public BizProduct update(Long id, ProductDto dto) {
        findById(id);
        String sku = dto.getSku().trim();
        ensureSkuUnique(sku, id);
        validateInventory(dto.getInventoryId());

        try {
            productMapper.update(null, new LambdaUpdateWrapper<BizProduct>()
                    .eq(BizProduct::getId, id)
                    .set(BizProduct::getSku, sku)
                    .set(BizProduct::getName, dto.getName().trim())
                    .set(BizProduct::getMainImage, trimToNull(dto.getMainImage()))
                    .set(BizProduct::getFrontUrl, trimToNull(dto.getFrontUrl()))
                    .set(BizProduct::getBackUrl, trimToNull(dto.getBackUrl()))
                    .set(BizProduct::getInventoryId, dto.getInventoryId())
                    .set(BizProduct::getRemark, trimToNull(dto.getRemark()))
                    .set(BizProduct::getUpdatedAt, LocalDateTime.now()));
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "SKU 为「" + sku + "」的商品已存在");
        }
        return findById(id);
    }

    @Transactional
    public void delete(Long id) {
        findById(id);
        if (productMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "商品不存在");
        }
    }

    private void enrichInventory(List<BizProduct> products) {
        if (products == null || products.isEmpty()) {
            return;
        }
        Set<Long> inventoryIds = products.stream()
                .map(BizProduct::getInventoryId)
                .filter(Objects::nonNull)
                .collect(Collectors.toSet());
        if (inventoryIds.isEmpty()) {
            return;
        }
        Map<Long, BizInventory> inventoryMap = inventoryMapper.selectBatchIds(inventoryIds).stream()
                .collect(Collectors.toMap(BizInventory::getId, Function.identity(), (a, b) -> a));
        for (BizProduct product : products) {
            if (product.getInventoryId() == null) {
                continue;
            }
            BizInventory inventory = inventoryMap.get(product.getInventoryId());
            if (inventory != null) {
                product.setInventorySku(inventory.getSku());
                product.setInventoryProductName(inventory.getProductName());
                product.setInventorySpec(inventory.getSpec());
                product.setInventoryColor(inventory.getColor());
                product.setInventorySize(inventory.getSize());
                product.setInventoryWarehouse(inventory.getWarehouse());
                product.setInventoryWarehouseLocation(inventory.getWarehouseLocation());
                product.setInventoryQuantity(inventory.getQuantity());
            }
        }
    }

    private void ensureSkuUnique(String sku, Long excludeId) {
        LambdaQueryWrapper<BizProduct> wrapper = new LambdaQueryWrapper<BizProduct>()
                .eq(BizProduct::getSku, sku)
                .ne(excludeId != null, BizProduct::getId, excludeId);
        if (productMapper.selectCount(wrapper) > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "SKU 为「" + sku + "」的商品已存在");
        }
    }

    private void validateInventory(Long inventoryId) {
        if (inventoryId == null) {
            return;
        }
        BizInventory inventory = inventoryMapper.selectById(inventoryId);
        if (inventory == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "绑定的库存记录不存在，请重新选择");
        }
    }

    private String trimToNull(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        return value.trim();
    }
}
