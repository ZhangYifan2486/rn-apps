package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Data
@TableName("datacenter_server")
public class DatacenterServer {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String ipAddress;

    private String networkType;

    private Long siteId;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String siteName;

    @TableField(exist = false)
    private String pingStatus;

    @TableField(exist = false)
    private LocalDateTime lastPingAt;

    @TableField(exist = false)
    private Long pingLatencyMs;

    @TableField(exist = false)
    private List<DatacenterServerService> services = new ArrayList<>();
}
