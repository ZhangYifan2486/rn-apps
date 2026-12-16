package com.example.javacustom.controller;

import com.example.javacustom.dto.ProductDto;
import com.example.javacustom.entity.BizProduct;
import com.example.javacustom.service.ProductImageService;
import com.example.javacustom.service.ProductService;
import com.example.javacustom.support.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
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
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;

/**
 * 商品管理接口：商品增删改查、绑定库存以及主图上传。
 */
@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Tag(name = "商品管理", description = "商品 SKU、主图、前后台链接、绑定库存管理")
public class ProductController {

    private final ProductService productService;
    private final ProductImageService productImageService;

    @GetMapping
    public ApiResponse<List<BizProduct>> list(@RequestParam(required = false) String keyword) {
        return ApiResponse.success(productService.list(keyword));
    }

    @GetMapping("/{id}")
    public ApiResponse<BizProduct> get(@PathVariable Long id) {
        return ApiResponse.success(productService.findById(id));
    }

    @PostMapping
    public ApiResponse<BizProduct> create(@RequestBody @Valid ProductDto dto) {
        return ApiResponse.success("商品已创建", productService.create(dto));
    }

    @PutMapping("/{id}")
    public ApiResponse<BizProduct> update(@PathVariable Long id, @RequestBody @Valid ProductDto dto) {
        return ApiResponse.success("商品已更新", productService.update(id, dto));
    }

    @DeleteMapping("/{id}")
    public ApiResponse<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return ApiResponse.success("商品已删除", null);
    }

    @PostMapping("/image")
    public ApiResponse<String> uploadImage(@RequestPart("file") MultipartFile file) throws IOException {
        return ApiResponse.success("主图上传成功", productImageService.upload(file));
    }
}
