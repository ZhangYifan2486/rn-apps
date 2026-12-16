package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.example.javacustom.dto.DatacenterServerDto;
import com.example.javacustom.dto.DatacenterServerServiceDto;
import com.example.javacustom.dto.DatacenterSiteDto;
import com.example.javacustom.entity.DatacenterServer;
import com.example.javacustom.entity.DatacenterServerService;
import com.example.javacustom.entity.DatacenterSite;
import com.example.javacustom.mapper.DatacenterServerMapper;
import com.example.javacustom.mapper.DatacenterServerServiceMapper;
import com.example.javacustom.mapper.DatacenterSiteMapper;
import com.example.javacustom.service.DatacenterMonitor;
import com.example.javacustom.service.DatacenterService;
import com.example.javacustom.support.ApiResponse;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.utils.IpAddressValidator;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
public class DatacenterServiceImpl extends ServiceImpl<DatacenterServerMapper, DatacenterServer>
        implements DatacenterService {

    private final DatacenterSiteMapper siteMapper;
    private final DatacenterServerServiceMapper serverServiceMapper;
    private final DatacenterMonitor monitor;

    public DatacenterServiceImpl(DatacenterSiteMapper siteMapper,
                                 DatacenterServerServiceMapper serverServiceMapper,
                                 DatacenterMonitor monitor) {
        this.siteMapper = siteMapper;
        this.serverServiceMapper = serverServiceMapper;
        this.monitor = monitor;
    }

    @Override
    public List<DatacenterSite> listSites() {
        return siteMapper.selectList(new LambdaQueryWrapper<DatacenterSite>()
                .orderByAsc(DatacenterSite::getName)
                .orderByAsc(DatacenterSite::getId));
    }

    @Override
    @Transactional
    public DatacenterSite createSite(DatacenterSiteDto dto) {
        DatacenterSite site = toSite(dto, null);
        ensureSiteNameAvailable(site.getName(), null);
        try {
            siteMapper.insert(site);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "场地名称已存在");
        }
        return findSite(site.getId());
    }

    @Override
    @Transactional
    public DatacenterSite updateSite(Long id, DatacenterSiteDto dto) {
        findSite(id);
        DatacenterSite updated = toSite(dto, id);
        ensureSiteNameAvailable(updated.getName(), id);
        try {
            siteMapper.update(null, new LambdaUpdateWrapper<DatacenterSite>()
                    .eq(DatacenterSite::getId, id)
                    .set(DatacenterSite::getName, updated.getName())
                    .set(DatacenterSite::getAddress, updated.getAddress())
                    .set(DatacenterSite::getLongitude, updated.getLongitude())
                    .set(DatacenterSite::getLatitude, updated.getLatitude())
                    .set(DatacenterSite::getDescription, updated.getDescription())
                    .set(DatacenterSite::getUpdatedAt, LocalDateTime.now()));
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "场地名称已存在");
        }
        return findSite(id);
    }

    @Override
    @Transactional
    public void deleteSite(Long id) {
        findSite(id);
        long assignedServers = count(new LambdaQueryWrapper<DatacenterServer>()
                .eq(DatacenterServer::getSiteId, id));
        if (assignedServers > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    "该场地仍绑定 " + assignedServers + " 台服务器，请先调整服务器场地");
        }
        if (siteMapper.deleteById(id) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "场地不存在");
        }
    }

    @Override
    public List<DatacenterServer> listServers() {
        List<DatacenterServer> servers = list(new LambdaQueryWrapper<DatacenterServer>()
                .orderByAsc(DatacenterServer::getName)
                .orderByAsc(DatacenterServer::getId));
        if (servers.isEmpty()) {
            return servers;
        }

        List<Long> serverIds = servers.stream().map(DatacenterServer::getId).toList();
        Collection<Long> siteIds = servers.stream()
                .map(DatacenterServer::getSiteId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, String> siteNames = siteIds.isEmpty()
                ? Map.of()
                : siteMapper.selectBatchIds(siteIds).stream()
                .collect(Collectors.toMap(DatacenterSite::getId, DatacenterSite::getName));
        List<DatacenterServerService> services = serverServiceMapper.selectList(
                new LambdaQueryWrapper<DatacenterServerService>()
                        .in(DatacenterServerService::getServerId, serverIds)
                        .orderByAsc(DatacenterServerService::getSortOrder)
                        .orderByAsc(DatacenterServerService::getId));
        Map<Long, List<DatacenterServerService>> servicesByServer = services.stream()
                .collect(Collectors.groupingBy(DatacenterServerService::getServerId));

        for (DatacenterServer server : servers) {
            server.setSiteName(server.getSiteId() == null ? null : siteNames.get(server.getSiteId()));
            DatacenterMonitor.ProbeStatus hostStatus = monitor.serverStatus(server.getId());
            server.setPingStatus(hostStatus.status());
            server.setLastPingAt(hostStatus.checkedAt());
            server.setPingLatencyMs(hostStatus.latencyMs());
            List<DatacenterServerService> serverServices = servicesByServer.getOrDefault(server.getId(), new ArrayList<>());
            serverServices.forEach(service -> {
                DatacenterMonitor.ProbeStatus status = monitor.serviceStatus(service.getId());
                service.setStatus(status.status());
                service.setLastCheckedAt(status.checkedAt());
                service.setLatencyMs(status.latencyMs());
            });
            server.setServices(serverServices);
        }
        return servers;
    }

    @Override
    @Transactional
    public DatacenterServer createServer(DatacenterServerDto dto) {
        DatacenterServer server = toServer(dto, null);
        server.setCreatedAt(LocalDateTime.now());
        server.setUpdatedAt(server.getCreatedAt());
        if (!save(server)) {
            throw new BusinessException(ApiResponse.CODE_ERROR, "创建服务器失败");
        }
        return server;
    }

    @Override
    @Transactional
    public DatacenterServer updateServer(Long id, DatacenterServerDto dto) {
        DatacenterServer existing = findServer(id);
        DatacenterServer updated = toServer(dto, id);
        baseMapper.update(null, new LambdaUpdateWrapper<DatacenterServer>()
                .eq(DatacenterServer::getId, id)
                .set(DatacenterServer::getName, updated.getName())
                .set(DatacenterServer::getIpAddress, updated.getIpAddress())
                .set(DatacenterServer::getNetworkType, updated.getNetworkType())
                .set(DatacenterServer::getSiteId, updated.getSiteId())
                .set(DatacenterServer::getDescription, updated.getDescription())
                .set(DatacenterServer::getUpdatedAt, LocalDateTime.now()));
        if (!existing.getIpAddress().equals(updated.getIpAddress())) {
            List<Long> serviceIds = serverServiceMapper.selectList(
                            new LambdaQueryWrapper<DatacenterServerService>()
                                    .eq(DatacenterServerService::getServerId, id))
                    .stream()
                    .map(DatacenterServerService::getId)
                    .toList();
            monitor.removeServer(id);
            serviceIds.forEach(monitor::removeService);
        }
        return findServer(id);
    }

    @Override
    @Transactional
    public void deleteServer(Long id) {
        findServer(id);
        List<Long> serviceIds = serverServiceMapper.selectList(
                        new LambdaQueryWrapper<DatacenterServerService>()
                                .eq(DatacenterServerService::getServerId, id))
                .stream()
                .map(DatacenterServerService::getId)
                .toList();
        if (removeById(id)) {
            monitor.removeServer(id);
            serviceIds.forEach(monitor::removeService);
            return;
        }
        throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "服务器不存在");
    }

    @Override
    @Transactional
    public DatacenterServerService createService(Long serverId, DatacenterServerServiceDto dto) {
        findServer(serverId);
        DatacenterServerService service = toService(serverId, dto, null);
        try {
            serverServiceMapper.insert(service);
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该服务器已登记此端口");
        }
        return service;
    }

    @Override
    @Transactional
    public DatacenterServerService updateService(Long serverId, Long serviceId, DatacenterServerServiceDto dto) {
        findServer(serverId);
        DatacenterServerService existing = findService(serverId, serviceId);
        DatacenterServerService updated = toService(serverId, dto, serviceId);
        try {
            serverServiceMapper.update(null, new LambdaUpdateWrapper<DatacenterServerService>()
                    .eq(DatacenterServerService::getId, serviceId)
                    .eq(DatacenterServerService::getServerId, serverId)
                    .set(DatacenterServerService::getName, updated.getName())
                    .set(DatacenterServerService::getPort, updated.getPort())
                    .set(DatacenterServerService::getDescription, updated.getDescription())
                    .set(DatacenterServerService::getSortOrder, updated.getSortOrder())
                    .set(DatacenterServerService::getUpdatedAt, LocalDateTime.now()));
        } catch (DuplicateKeyException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "该服务器已登记此端口");
        }
        if (!existing.getPort().equals(updated.getPort())) {
            monitor.removeService(serviceId);
        }
        return findService(serverId, serviceId);
    }

    @Override
    @Transactional
    public void deleteService(Long serverId, Long serviceId) {
        findService(serverId, serviceId);
        if (serverServiceMapper.delete(new LambdaQueryWrapper<DatacenterServerService>()
                .eq(DatacenterServerService::getId, serviceId)
                .eq(DatacenterServerService::getServerId, serverId)) == 0) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "服务不存在");
        }
        monitor.removeService(serviceId);
    }

    private DatacenterSite findSite(Long id) {
        DatacenterSite site = siteMapper.selectById(id);
        if (site == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "场地不存在");
        }
        return site;
    }

    private DatacenterServer findServer(Long id) {
        DatacenterServer server = getById(id);
        if (server == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "服务器不存在");
        }
        return server;
    }

    private DatacenterServerService findService(Long serverId, Long serviceId) {
        DatacenterServerService service = serverServiceMapper.selectOne(
                new LambdaQueryWrapper<DatacenterServerService>()
                        .eq(DatacenterServerService::getId, serviceId)
                        .eq(DatacenterServerService::getServerId, serverId));
        if (service == null) {
            throw new BusinessException(ApiResponse.CODE_NOT_FOUND, "服务不存在");
        }
        return service;
    }

    private DatacenterSite toSite(DatacenterSiteDto dto, Long id) {
        BigDecimal longitude = dto.getLongitude();
        BigDecimal latitude = dto.getLatitude();
        if ((longitude == null) != (latitude == null)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "经度和纬度必须同时填写");
        }
        if (longitude != null) {
            longitude = normalizeCoordinate(longitude, "经度",
                    new BigDecimal("-180"), new BigDecimal("180"));
            latitude = normalizeCoordinate(latitude, "纬度",
                    new BigDecimal("-90"), new BigDecimal("90"));
        }
        DatacenterSite site = new DatacenterSite();
        site.setId(id);
        site.setName(requiredText(dto.getName(), "场地名称"));
        site.setAddress(trimToNull(dto.getAddress()));
        site.setLongitude(longitude);
        site.setLatitude(latitude);
        site.setDescription(trimToNull(dto.getDescription()));
        site.setUpdatedAt(LocalDateTime.now());
        return site;
    }

    private BigDecimal normalizeCoordinate(BigDecimal value, String label, BigDecimal min, BigDecimal max) {
        if (value.compareTo(min) < 0 || value.compareTo(max) > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST,
                    label + "必须在 " + min.toPlainString() + " 到 " + max.toPlainString() + " 之间");
        }
        try {
            return value.setScale(6, RoundingMode.UNNECESSARY);
        } catch (ArithmeticException e) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, label + "最多保留六位小数");
        }
    }

    private DatacenterServer toServer(DatacenterServerDto dto, Long id) {
        String ipAddress = requiredText(dto.getIpAddress(), "服务器 IP");
        validateIpAddress(ipAddress);
        String networkType = requiredText(dto.getNetworkType(), "网络类型");
        if (!"PUBLIC".equals(networkType) && !"INTERNAL".equals(networkType)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "网络类型必须是公网或内网");
        }
        if (dto.getSiteId() != null) {
            findSite(dto.getSiteId());
        }
        DatacenterServer server = new DatacenterServer();
        server.setId(id);
        server.setName(requiredText(dto.getName(), "服务器名称"));
        server.setIpAddress(ipAddress);
        server.setNetworkType(networkType);
        server.setSiteId(dto.getSiteId());
        server.setDescription(trimToNull(dto.getDescription()));
        return server;
    }

    private DatacenterServerService toService(Long serverId, DatacenterServerServiceDto dto, Long id) {
        DatacenterServerService service = new DatacenterServerService();
        service.setId(id);
        service.setServerId(serverId);
        service.setName(requiredText(dto.getName(), "服务名称"));
        service.setPort(dto.getPort());
        service.setDescription(trimToNull(dto.getDescription()));
        service.setSortOrder(dto.getSortOrder() == null ? 0 : dto.getSortOrder());
        service.setUpdatedAt(LocalDateTime.now());
        return service;
    }

    private void ensureSiteNameAvailable(String name, Long excludeId) {
        long count = siteMapper.selectCount(new LambdaQueryWrapper<DatacenterSite>()
                .eq(DatacenterSite::getName, name)
                .ne(excludeId != null, DatacenterSite::getId, excludeId));
        if (count > 0) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "场地名称已存在");
        }
    }

    private void validateIpAddress(String ipAddress) {
        if (!IpAddressValidator.isValid(ipAddress)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, "请输入有效的 IPv4 或 IPv6 地址");
        }
    }

    private String requiredText(String value, String fieldName) {
        if (!StringUtils.hasText(value)) {
            throw new BusinessException(ApiResponse.CODE_BAD_REQUEST, fieldName + "不能为空");
        }
        return value.trim();
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
