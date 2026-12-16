package com.example.javacustom.controller;

import com.example.javacustom.dto.DatacenterServerDto;
import com.example.javacustom.dto.DatacenterServerServiceDto;
import com.example.javacustom.dto.DatacenterSiteDto;
import com.example.javacustom.entity.DatacenterServer;
import com.example.javacustom.entity.DatacenterServerService;
import com.example.javacustom.entity.DatacenterSite;
import com.example.javacustom.service.DatacenterService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/datacenter")
@RequiredArgsConstructor
@Tag(name = "机房管理", description = "场地、服务器及已登记服务管理")
public class DatacenterController {

    private final DatacenterService datacenterService;

    @GetMapping("/sites")
    public ApiResponse<List<DatacenterSite>> listSites() {
        return ApiResponse.success(datacenterService.listSites());
    }

    @PostMapping("/sites")
    public ApiResponse<DatacenterSite> createSite(@RequestBody @Valid DatacenterSiteDto dto) {
        return ApiResponse.success("场地创建成功", datacenterService.createSite(dto));
    }

    @PutMapping("/sites/{id}")
    public ApiResponse<DatacenterSite> updateSite(@PathVariable Long id,
                                                   @RequestBody @Valid DatacenterSiteDto dto) {
        return ApiResponse.success("场地已更新", datacenterService.updateSite(id, dto));
    }

    @DeleteMapping("/sites/{id}")
    public ApiResponse<Void> deleteSite(@PathVariable Long id) {
        datacenterService.deleteSite(id);
        return ApiResponse.success("场地已删除", null);
    }

    @GetMapping("/servers")
    public ApiResponse<List<DatacenterServer>> listServers() {
        return ApiResponse.success(datacenterService.listServers());
    }

    @PostMapping("/servers")
    public ApiResponse<DatacenterServer> createServer(@RequestBody @Valid DatacenterServerDto dto) {
        return ApiResponse.success("服务器创建成功", datacenterService.createServer(dto));
    }

    @PutMapping("/servers/{id}")
    public ApiResponse<DatacenterServer> updateServer(@PathVariable Long id,
                                                       @RequestBody @Valid DatacenterServerDto dto) {
        return ApiResponse.success("服务器已更新", datacenterService.updateServer(id, dto));
    }

    @DeleteMapping("/servers/{id}")
    public ApiResponse<Void> deleteServer(@PathVariable Long id) {
        datacenterService.deleteServer(id);
        return ApiResponse.success("服务器已删除", null);
    }

    @PostMapping("/servers/{serverId}/services")
    public ApiResponse<DatacenterServerService> createService(@PathVariable Long serverId,
                                                                @RequestBody @Valid DatacenterServerServiceDto dto) {
        return ApiResponse.success("服务已添加", datacenterService.createService(serverId, dto));
    }

    @PutMapping("/servers/{serverId}/services/{serviceId}")
    public ApiResponse<DatacenterServerService> updateService(@PathVariable Long serverId,
                                                               @PathVariable Long serviceId,
                                                               @RequestBody @Valid DatacenterServerServiceDto dto) {
        return ApiResponse.success("服务已更新",
                datacenterService.updateService(serverId, serviceId, dto));
    }

    @DeleteMapping("/servers/{serverId}/services/{serviceId}")
    public ApiResponse<Void> deleteService(@PathVariable Long serverId, @PathVariable Long serviceId) {
        datacenterService.deleteService(serverId, serviceId);
        return ApiResponse.success("服务已删除", null);
    }
}
