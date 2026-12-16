package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("datacenter_site")
public class DatacenterSite {

    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    private String name;

    private String address;

    /** 经度（WGS84） */
    private BigDecimal longitude;

    /** 纬度（WGS84） */
    private BigDecimal latitude;

    private String description;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
