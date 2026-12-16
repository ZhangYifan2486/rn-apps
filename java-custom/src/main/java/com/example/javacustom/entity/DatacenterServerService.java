package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("datacenter_server_service")
public class DatacenterServerService {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private Long serverId;

    private String name;

    private Integer port;

    private String description;

    private Integer sortOrder;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;

    @TableField(exist = false)
    private String status;

    @TableField(exist = false)
    private LocalDateTime lastCheckedAt;

    @TableField(exist = false)
    private Long latencyMs;
}
