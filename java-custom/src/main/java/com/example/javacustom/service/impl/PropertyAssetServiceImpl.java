package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.PropertyAssetDto;
import com.example.javacustom.entity.PropertyAsset;
import com.example.javacustom.entity.PropertyAssetLog;
import com.example.javacustom.mapper.PropertyAssetLogMapper;
import com.example.javacustom.mapper.PropertyAssetMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.PropertyAssetService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import org.springframework.stereotype.Service;
import com.example.javacustom.service.PropertyDataScope;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 资产树及生命周期操作记录。
 */
@Service
public class PropertyAssetServiceImpl extends ServiceImpl<PropertyAssetMapper, PropertyAsset>
        implements PropertyAssetService {

    private static final String STATUS_ACTIVE = "ACTIVE";
    private static final String STATUS_CONSUMED = "CONSUMED";
    private static final String STATUS_ARCHIVED = "ARCHIVED";
    private static final int MAX_MONEY_PRECISION = 18;
    private static final BigDecimal ZERO_VALUE = new BigDecimal("0.00");

    private final PropertyAssetLogMapper logMapper;
    private final SysStaffMapper staffMapper;

    public PropertyAssetServiceImpl(PropertyAssetLogMapper logMapper, SysStaffMapper staffMapper) {
        this.logMapper = logMapper;
        this.staffMapper = staffMapper;
    }

    private LambdaQueryWrapper<PropertyAsset> scoped() {
        return PropertyDataScope.filter(staffMapper, new LambdaQueryWrapper<PropertyAsset>(), PropertyAsset::getCreatorStaffId, PropertyAsset::getCreatorType);
    }

    @Override
    public List<PropertyAsset> listTree() {
        List<PropertyAsset> assets = list(scoped()
                .orderByAsc(PropertyAsset::getId));
        Map<Long, PropertyAsset> byId = new LinkedHashMap<>();
        for (PropertyAsset asset : assets) {
            asset.setChildren(new ArrayList<>());
            byId.put(asset.getId(), asset);
        }
        List<PropertyAsset> roots = new ArrayList<>();
        for (PropertyAsset asset : assets) {
            PropertyAsset parent = asset.getParentId() == null ? null : byId.get(asset.getParentId());
            if (parent == null) {
                roots.add(asset);
            } else {
                parent.getChildren().add(asset);
            }
        }
        Map<Long, BigDecimal> effectiveValues = computeEffectiveValues(assets);
        for (PropertyAsset asset : assets) {
            BigDecimal value = effectiveValues.get(asset.getId());
            if (value != null) {
                asset.setEstimatedValue(value);
            }
        }
        return roots;
    }

    @Override
    public PropertyAsset findById(Long id) {
        PropertyAsset asset = getById(id);
        if (asset == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资产不存在");
        }
        PropertyDataScope.checkRead(staffMapper, asset.getCreatorStaffId(), asset.getCreatorType());
        applyEffectiveValue(asset);
        return asset;
    }

    @Override
    @Transactional
    public PropertyAsset create(PropertyAssetDto dto, String operatorUsername) {
        validateStaff(dto.getManagerStaffId(), "管理人");
        dto.setOwnerStaffId(PropertyDataScope.owner(staffMapper, dto.getOwnerStaffId()));
        validateStaff(dto.getOwnerStaffId(), "所属人");
        ensureValidParent(null, dto.getParentId());
        requireSameOwner(dto, PropertyDataScope.staffId(staffMapper) == null ? "ADMIN" : "STAFF", PropertyDataScope.staffId(staffMapper));

        LocalDateTime now = LocalDateTime.now();
        BigDecimal estimatedValue = normalizedMoney(dto.getEstimatedValue(), "预估价值");
        BigDecimal purchasePrice = dto.getPurchasePrice() == null
                ? null : normalizedMoney(dto.getPurchasePrice(), "购入金额");
        PropertyAsset asset = new PropertyAsset();
        asset.setParentId(dto.getParentId());
        asset.setName(requiredText(dto.getName(), "资产名称"));
        asset.setCategory(trimToNull(dto.getCategory()));
        asset.setIcon(trimToNull(dto.getIcon()));
        asset.setEstimatedValue(estimatedValue);
        asset.setPurchasePrice(purchasePrice);
        asset.setPurchaseDate(dto.getPurchaseDate());
        asset.setManagerStaffId(dto.getManagerStaffId());
        asset.setOwnerStaffId(dto.getOwnerStaffId());
        asset.setRemark(trimToNull(dto.getRemark()));
        asset.setStatus(STATUS_ACTIVE);
        asset.setCreatedBy(operatorUsername);
        Long creatorStaffId = PropertyDataScope.staffId(staffMapper);
        asset.setCreatorType(creatorStaffId == null ? "ADMIN" : "STAFF");
        asset.setCreatorStaffId(creatorStaffId);
        asset.setCreatedAt(now);
        asset.setUpdatedAt(now);
        if (!save(asset)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建资产失败");
        }

        boolean purchased = purchasePrice != null && purchasePrice.signum() > 0;
        appendLog(asset, purchased ? "PURCHASE" : "CREATE", purchasePrice, null, estimatedValue,
                null, STATUS_ACTIVE, operatorUsername,
                defaultRemark(dto.getRemark(), purchased ? "购入资产" : "登记资产"));
        refreshAncestorValues(dto.getParentId());
        return findById(asset.getId());
    }

    @Override
    @Transactional
    public PropertyAsset update(Long id, PropertyAssetDto dto, String operatorUsername) {
        PropertyAsset asset = lockAsset(id);
        ensureActive(asset);
        validateStaff(dto.getManagerStaffId(), "管理人");
        dto.setOwnerStaffId(PropertyDataScope.owner(staffMapper, dto.getOwnerStaffId()));
        validateStaff(dto.getOwnerStaffId(), "所属人");
        ensureValidParent(id, dto.getParentId());
        requireSameOwner(dto, asset.getCreatorType(), asset.getCreatorStaffId());
        long otherOwners = count(new LambdaQueryWrapper<PropertyAsset>().eq(PropertyAsset::getParentId, id)
                .apply("NOT (owner_staff_id <=> {0})", dto.getOwnerStaffId()));
        if (otherOwners > 0) throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父子资产所属人必须一致");

        List<PropertyAsset> all = listValueNodes();
        Map<Long, BigDecimal> effectiveValues = computeEffectiveValues(all);
        boolean hasChildren = all.stream().anyMatch(item -> id.equals(item.getParentId()));
        BigDecimal before = effectiveValues.get(id);
        if (before == null) {
            before = storedValue(asset);
        }
        BigDecimal after = hasChildren ? before : normalizedMoney(dto.getEstimatedValue(), "预估价值");

        Long previousParentId = asset.getParentId();
        Long nextParentId = dto.getParentId();
        asset.setParentId(nextParentId);
        asset.setName(requiredText(dto.getName(), "资产名称"));
        asset.setCategory(trimToNull(dto.getCategory()));
        asset.setIcon(trimToNull(dto.getIcon()));
        asset.setEstimatedValue(after);
        asset.setManagerStaffId(dto.getManagerStaffId());
        asset.setOwnerStaffId(dto.getOwnerStaffId());
        asset.setRemark(trimToNull(dto.getRemark()));
        asset.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(asset) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资产不存在");
        }

        appendLog(asset, "UPDATE", null, before, after, STATUS_ACTIVE, STATUS_ACTIVE,
                operatorUsername, defaultRemark(dto.getRemark(), "更新资产信息"));
        if (Objects.equals(previousParentId, nextParentId)) {
            if (!hasChildren) {
                refreshAncestorValues(nextParentId);
            }
        } else {
            refreshAncestorValues(previousParentId);
            refreshAncestorValues(nextParentId);
        }
        return findById(id);
    }

    @Override
    @Transactional
    public void consume(Long id, String operatorUsername, String remark) {
        changeStatus(id, STATUS_CONSUMED, "CONSUME", operatorUsername, remark);
    }

    @Override
    @Transactional
    public void archive(Long id, String operatorUsername, String remark) {
        changeStatus(id, STATUS_ARCHIVED, "ARCHIVE", operatorUsername, remark);
    }

    @Override
    public IPage<PropertyAssetLog> queryLogs(Long assetId, long current, long size) {
        findById(assetId);
        return queryLogPage(current, size, assetId, null, null, null, null);
    }

    @Override
    public IPage<PropertyAssetLog> queryLogPage(long current, long size, Long assetId, String category,
                                                String action, LocalDateTime startAt, LocalDateTime endAt) {
        LambdaQueryWrapper<PropertyAssetLog> query = new LambdaQueryWrapper<PropertyAssetLog>()
                .eq(assetId != null, PropertyAssetLog::getAssetId, assetId)
                .eq(StringUtils.hasText(action), PropertyAssetLog::getAction, trimToNull(action))
                .ge(startAt != null, PropertyAssetLog::getCreatedAt, startAt)
                .le(endAt != null, PropertyAssetLog::getCreatedAt, endAt);
        if (StringUtils.hasText(category)) {
            List<Long> assetIds = list(scoped()
                            .select(PropertyAsset::getId)
                            .eq(PropertyAsset::getCategory, category.trim()))
                    .stream()
                    .map(PropertyAsset::getId)
                    .toList();
            if (assetIds.isEmpty()) {
                Page<PropertyAssetLog> emptyPage = new Page<>(safeCurrent(current), safeSize(size), 0);
                emptyPage.setRecords(new ArrayList<>());
                return emptyPage;
            }
            query.in(PropertyAssetLog::getAssetId, assetIds);
        }

        Long currentStaffId = PropertyDataScope.staffId(staffMapper);
        if (currentStaffId != null) {
            query.inSql(PropertyAssetLog::getAssetId,
                    "SELECT id FROM property_asset WHERE creator_type = 'ADMIN' OR creator_staff_id = " + currentStaffId);
        }
        IPage<PropertyAssetLog> page = logMapper.selectPage(
                new Page<>(safeCurrent(current), safeSize(size)),
                query.orderByDesc(PropertyAssetLog::getCreatedAt).orderByDesc(PropertyAssetLog::getId));
        List<Long> assetIds = page.getRecords().stream()
                .map(PropertyAssetLog::getAssetId)
                .distinct()
                .toList();
        if (!assetIds.isEmpty()) {
            Map<Long, PropertyAsset> assetsById = listByIds(assetIds).stream()
                    .collect(Collectors.toMap(PropertyAsset::getId, asset -> asset,
                            (first, ignored) -> first));
            page.getRecords().forEach(log -> {
                PropertyAsset asset = assetsById.get(log.getAssetId());
                if (asset != null) {
                    log.setAssetName(asset.getName());
                    log.setCategory(asset.getCategory());
                }
            });
        }
        return page;
    }

    private void changeStatus(Long id, String nextStatus, String action, String operatorUsername, String remark) {
        PropertyAsset asset = lockAsset(id);
        ensureActive(asset);
        long activeChildren = count(scoped()
                .eq(PropertyAsset::getParentId, id)
                .eq(PropertyAsset::getStatus, STATUS_ACTIVE));
        if (activeChildren > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "请先消耗或归档该资产下的启用子资产");
        }

        BigDecimal value = effectiveValueOf(asset);
        asset.setStatus(nextStatus);
        asset.setUpdatedAt(LocalDateTime.now());
        if (baseMapper.updateById(asset) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资产不存在");
        }
        appendLog(asset, action, null, value, value, STATUS_ACTIVE, nextStatus, operatorUsername,
                defaultRemark(remark, "CONSUME".equals(action) ? "消耗资产" : "归档资产"));
    }

    private PropertyAsset lockAsset(Long id) {
        PropertyAsset asset = baseMapper.selectOne(scoped()
                .eq(PropertyAsset::getId, id)
                .last("FOR UPDATE"));
        if (asset == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资产不存在");
        }
        PropertyDataScope.checkWrite(staffMapper, asset.getCreatorStaffId(), asset.getOwnerStaffId(), asset.getCreatorType());
        return asset;
    }

    private void requireSameOwner(PropertyAssetDto dto, String creatorType, Long creatorStaffId) {
        if (dto.getParentId() == null) return;
        PropertyAsset parent = getById(dto.getParentId());
        if (parent == null) throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "父级资产不存在");
        PropertyDataScope.checkWrite(staffMapper, parent.getCreatorStaffId(), parent.getOwnerStaffId(), parent.getCreatorType());
        if (!Objects.equals(creatorType, parent.getCreatorType()) || !Objects.equals(creatorStaffId, parent.getCreatorStaffId())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父子资产必须具有相同的可见范围");
        }
        Long creatorId = PropertyDataScope.staffId(staffMapper);
        if (creatorId != null && !creatorId.equals(parent.getCreatorStaffId())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "个人资产只能挂在本人创建的资产下");
        }
        if (!Objects.equals(parent.getOwnerStaffId(), dto.getOwnerStaffId())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父子资产所属人必须一致");
        }
    }

    private void ensureValidParent(Long assetId, Long parentId) {
        if (parentId == null) {
            return;
        }
        if (parentId.equals(assetId)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资产不能设置自身为父级");
        }

        Long ancestorId = parentId;
        List<Long> visited = new ArrayList<>();
        while (ancestorId != null) {
            if (ancestorId.equals(assetId) || visited.contains(ancestorId)) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "资产父子关系不能形成循环");
            }
            visited.add(ancestorId);
            PropertyAsset ancestor = getById(ancestorId);
            if (ancestor == null) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "父级资产不存在");
            }
            PropertyDataScope.checkWrite(staffMapper, ancestor.getCreatorStaffId(), ancestor.getOwnerStaffId(), ancestor.getCreatorType());
            if (!STATUS_ACTIVE.equals(ancestor.getStatus())) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "不能将已归档或消耗的资产设为父级");
            }
            ancestorId = ancestor.getParentId();
        }
    }

    private void appendLog(PropertyAsset asset, String action, BigDecimal amount, BigDecimal valueBefore,
                           BigDecimal valueAfter, String statusBefore, String statusAfter,
                           String operatorUsername, String remark) {
        PropertyAssetLog log = new PropertyAssetLog();
        log.setAssetId(asset.getId());
        log.setAction(action);
        log.setAmount(amount);
        log.setValueBefore(valueBefore);
        log.setValueAfter(valueAfter);
        log.setStatusBefore(statusBefore);
        log.setStatusAfter(statusAfter);
        log.setOperatorUsername(operatorUsername);
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        if (logMapper.insert(log) == 0) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "资产操作记录保存失败");
        }
    }

    private List<PropertyAsset> listValueNodes() {
        return list(scoped().orderByAsc(PropertyAsset::getId));
    }

    private Map<Long, BigDecimal> computeEffectiveValues(List<PropertyAsset> assets) {
        Map<Long, List<PropertyAsset>> childrenByParent = new HashMap<>();
        for (PropertyAsset asset : assets) {
            if (asset.getId() == null || asset.getParentId() == null) {
                continue;
            }
            childrenByParent.computeIfAbsent(asset.getParentId(), key -> new ArrayList<>()).add(asset);
        }
        Map<Long, BigDecimal> memo = new HashMap<>();
        for (PropertyAsset asset : assets) {
            if (asset.getId() != null) {
                effectiveValue(asset, childrenByParent, memo, new HashSet<>());
            }
        }
        return memo;
    }

    private BigDecimal effectiveValue(PropertyAsset asset, Map<Long, List<PropertyAsset>> childrenByParent,
                                      Map<Long, BigDecimal> memo, Set<Long> visiting) {
        Long id = asset.getId();
        BigDecimal cached = memo.get(id);
        if (cached != null) {
            return cached;
        }
        List<PropertyAsset> children = childrenByParent.get(id);
        if (children == null || children.isEmpty()) {
            BigDecimal leafValue = storedValue(asset);
            memo.put(id, leafValue);
            return leafValue;
        }
        if (!visiting.add(id)) {
            return storedValue(asset);
        }
        BigDecimal total = ZERO_VALUE;
        for (PropertyAsset child : children) {
            total = total.add(effectiveValue(child, childrenByParent, memo, visiting));
        }
        visiting.remove(id);
        memo.put(id, total);
        return total;
    }

    private BigDecimal storedValue(PropertyAsset asset) {
        BigDecimal value = asset.getEstimatedValue();
        return value == null ? ZERO_VALUE : value.setScale(2, RoundingMode.HALF_UP);
    }

    private void applyEffectiveValue(PropertyAsset asset) {
        BigDecimal value = computeEffectiveValues(listValueNodes()).get(asset.getId());
        if (value != null) {
            asset.setEstimatedValue(value);
        }
    }

    private BigDecimal effectiveValueOf(PropertyAsset asset) {
        BigDecimal value = computeEffectiveValues(listValueNodes()).get(asset.getId());
        return value == null ? storedValue(asset) : value;
    }

    /**
     * 子资产金额变动后，自下而上重算祖先资产的预估价值并持久化。
     */
    private void refreshAncestorValues(Long startAssetId) {
        if (startAssetId == null) {
            return;
        }
        List<PropertyAsset> all = list(scoped()
                .orderByAsc(PropertyAsset::getId));
        Map<Long, PropertyAsset> byId = new LinkedHashMap<>();
        for (PropertyAsset asset : all) {
            byId.put(asset.getId(), asset);
        }
        Map<Long, BigDecimal> effectiveValues = computeEffectiveValues(all);
        Set<Long> visited = new HashSet<>();
        Long cursor = startAssetId;
        while (cursor != null && visited.add(cursor)) {
            PropertyAsset node = byId.get(cursor);
            if (node == null) {
                break;
            }
            BigDecimal newValue = effectiveValues.get(cursor);
            if (newValue == null) {
                break;
            }
            if (newValue.precision() > MAX_MONEY_PRECISION) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "子资产预估价值合计超出可保存范围");
            }
            if (storedValue(node).compareTo(newValue) != 0) {
                node.setEstimatedValue(newValue);
                node.setUpdatedAt(LocalDateTime.now());
                if (baseMapper.updateById(node) == 0) {
                    throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "资产不存在");
                }
            }
            cursor = node.getParentId();
        }
    }

    private void validateStaff(Long staffId, String label) {
        if (staffId != null && staffMapper.selectById(staffId) == null) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "对应的职员不存在");
        }
    }

    private void ensureActive(PropertyAsset asset) {
        if (!STATUS_ACTIVE.equals(asset.getStatus())) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "已消耗或归档的资产不能修改");
        }
    }

    private BigDecimal normalizedMoney(BigDecimal value, String label) {
        if (value == null || value.signum() < 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "无效");
        }
        try {
            BigDecimal normalized = value.setScale(2, RoundingMode.UNNECESSARY);
            if (normalized.precision() > MAX_MONEY_PRECISION) {
                throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "超出可保存范围");
            }
            return normalized;
        } catch (ArithmeticException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "最多保留两位小数");
        }
    }

    private String requiredText(String value, String label) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "不能为空");
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String defaultRemark(String value, String fallback) {
        return StringUtils.hasText(value) ? value.trim() : fallback;
    }

    private long safeCurrent(long current) {
        return Math.max(current, 1);
    }

    private long safeSize(long size) {
        return Math.min(Math.max(size, 1), 100);
    }
}
