package com.example.javacustom.service;

import com.example.javacustom.dto.DatacenterServerDto;
import com.example.javacustom.dto.DatacenterServerServiceDto;
import com.example.javacustom.dto.DatacenterSiteDto;
import com.example.javacustom.entity.DatacenterServer;
import com.example.javacustom.entity.DatacenterServerService;
import com.example.javacustom.entity.DatacenterSite;

import java.util.List;

public interface DatacenterService {

    List<DatacenterSite> listSites();

    DatacenterSite createSite(DatacenterSiteDto dto);

    DatacenterSite updateSite(Long id, DatacenterSiteDto dto);

    void deleteSite(Long id);

    List<DatacenterServer> listServers();

    DatacenterServer createServer(DatacenterServerDto dto);

    DatacenterServer updateServer(Long id, DatacenterServerDto dto);

    void deleteServer(Long id);

    DatacenterServerService createService(Long serverId, DatacenterServerServiceDto dto);

    DatacenterServerService updateService(Long serverId, Long serviceId, DatacenterServerServiceDto dto);

    void deleteService(Long serverId, Long serviceId);
}
