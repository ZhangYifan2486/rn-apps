package com.example.javacustom.controller;

import com.example.javacustom.dto.InventoryAdjustDto;
import com.example.javacustom.dto.InventoryDto;
import com.example.javacustom.entity.BizInventory;
import com.example.javacustom.entity.BizInventoryLog;
import com.example.javacustom.interceptor.JwtInterceptor;
import com.example.javacustom.service.InventoryService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 库存管理接口：库存记录增删改查、入库 / 扣减库存以及出入库流水查询。
 */
@RestController
@RequestMapping("/api/inventory")
@RequiredArgsConstructor
@Tag(name = "库存管理", description = "货物库存查询、新增、编辑、删除、库存增加/扣减及出入库流水")
public class InventoryController {

    private final InventoryService inventoryService;

    @GetMapping
    public ApiResponse<List<BizInventory>> list(@RequestParam(required = false) String keyword,
                                                @RequestParam(required = false) String warehouse) {
        return ApiResponse.success(inventoryService.list(keyword, warehouse));
    }

    @GetMapping("/logs")
    public ApiResponse<List<BizInventoryLog>> logs(@RequestParam(required = false) Long inventoryId,
                                                   @RequestParam(required = false) String keyword,
                                                   @RequestParam(required = false) String changeType) {
        return ApiResponse.success(inventoryService.logs(inventoryId, keyword, changeType));
    }

    @GetMapping("/{id}")
    public ApiResponse<BizInventory> get(@PathVariable Long id) {
        return ApiResponse.success(inventoryService.findById(id));
    }

    @PostMapping
    public ApiResponse<BizInventory> create(@RequestBody @Valid InventoryDto dto) {
        return ApiResponse.success("库存记录已新增", inventoryService.create(dto));
    }

    @PutMapping("/{id}")
    public ApiResponse<BizInventory> update(HttpServletRequest request,
                                            @PathVariable Long id,
                                            @RequestBody @Valid InventoryDto dto) {
        return ApiResponse.success("库存记录已更新",
                inventoryService.update(id, dto, JwtInterceptor.getLoginUsername(request)));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        inventoryService.delete(id);
        return ApiResponse.success("库存记录已删除", null);
    }

    @PostMapping("/{id}/adjust")
    public ApiResponse<BizInventory> adjust(HttpServletRequest request,
                                            @PathVariable Long id,
                                            @RequestBody @Valid InventoryAdjustDto dto) {
        BizInventory inventory = inventoryService.adjust(
                id, dto.getDelta(), dto.getRemark(), JwtInterceptor.getLoginUsername(request));
        String action = dto.getDelta() > 0 ? "库存已增加" : "库存已扣减";
        return ApiResponse.success(action, inventory);
    }
}
