package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.example.javacustom.entity.DatacenterServer;
import com.example.javacustom.entity.DatacenterServerService;
import com.example.javacustom.mapper.DatacenterServerMapper;
import com.example.javacustom.mapper.DatacenterServerServiceMapper;
import jakarta.annotation.PreDestroy;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.net.ConnectException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.SocketTimeoutException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

@Slf4j
@Component
@RequiredArgsConstructor
public class DatacenterMonitor {

    private static final int CONNECT_TIMEOUT_MS = 800;
    private static final int WORKER_COUNT = 8;

    private final DatacenterServerMapper serverMapper;
    private final DatacenterServerServiceMapper serviceMapper;
    private final ExecutorService executor = Executors.newFixedThreadPool(WORKER_COUNT);
    private final Map<Long, ProbeStatus> serverStatuses = new ConcurrentHashMap<>();
    private final Map<Long, ProbeStatus> serviceStatuses = new ConcurrentHashMap<>();

    @Scheduled(
            fixedDelayString = "${datacenter.monitor.interval-ms:30000}",
            initialDelayString = "${datacenter.monitor.initial-delay-ms:5000}"
    )
    public void refreshConfiguredTargets() {
        List<DatacenterServer> servers = serverMapper.selectList(null);
        if (servers.isEmpty()) {
            return;
        }
        List<DatacenterServerService> services = serviceMapper.selectList(
                new LambdaQueryWrapper<DatacenterServerService>()
                        .orderByAsc(DatacenterServerService::getSortOrder)
                        .orderByAsc(DatacenterServerService::getId));
        Map<Long, List<DatacenterServerService>> servicesByServer = services.stream()
                .collect(java.util.stream.Collectors.groupingBy(DatacenterServerService::getServerId));

        CompletableFuture<?>[] probes = servers.stream()
                .map(server -> CompletableFuture.runAsync(
                        () -> refreshServer(server, servicesByServer.getOrDefault(server.getId(), List.of())),
                        executor))
                .toArray(CompletableFuture[]::new);
        CompletableFuture.allOf(probes).join();
    }

    public ProbeStatus serverStatus(Long serverId) {
        return serverStatuses.getOrDefault(serverId, ProbeStatus.unknown());
    }

    public ProbeStatus serviceStatus(Long serviceId) {
        return serviceStatuses.getOrDefault(serviceId, ProbeStatus.unknown());
    }

    public void removeServer(Long serverId) {
        serverStatuses.remove(serverId);
    }

    public void removeService(Long serviceId) {
        serviceStatuses.remove(serviceId);
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    private void refreshServer(DatacenterServer server, List<DatacenterServerService> services) {
        serverStatuses.put(server.getId(), probeHost(server.getIpAddress()));
        for (DatacenterServerService service : services) {
            serviceStatuses.put(service.getId(), probePort(server.getIpAddress(), service.getPort()));
        }
    }

    private ProbeStatus probeHost(String ipAddress) {
        LocalDateTime checkedAt = LocalDateTime.now();
        long start = System.nanoTime();
        try {
            boolean reachable = InetAddress.getByName(ipAddress).isReachable(CONNECT_TIMEOUT_MS);
            return new ProbeStatus(
                    reachable ? "UP" : "DOWN",
                    checkedAt,
                    reachable ? elapsedMillis(start) : null);
        } catch (IOException e) {
            log.debug("Host reachability check failed for {}: {}", ipAddress, e.getMessage());
            return new ProbeStatus("UNKNOWN", checkedAt, null);
        }
    }

    private ProbeStatus probePort(String ipAddress, Integer port) {
        LocalDateTime checkedAt = LocalDateTime.now();
        long start = System.nanoTime();
        try (Socket socket = new Socket()) {
            socket.connect(new InetSocketAddress(InetAddress.getByName(ipAddress), port), CONNECT_TIMEOUT_MS);
            return new ProbeStatus("UP", checkedAt, elapsedMillis(start));
        } catch (ConnectException | SocketTimeoutException e) {
            return new ProbeStatus("DOWN", checkedAt, null);
        } catch (IOException e) {
            log.debug("TCP port check failed for {}:{}: {}", ipAddress, port, e.getMessage());
            return new ProbeStatus("UNKNOWN", checkedAt, null);
        }
    }

    private long elapsedMillis(long start) {
        return (System.nanoTime() - start) / 1_000_000;
    }

    public record ProbeStatus(String status, LocalDateTime checkedAt, Long latencyMs) {

        static ProbeStatus unknown() {
            return new ProbeStatus("UNKNOWN", null, null);
        }
    }
}
