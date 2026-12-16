package com.example.javacustom.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * NFC 设备实体，对应数据库表 nfc_device。
 * <p>
 * 业务流转：
 * <ul>
 *     <li>保安（role=保安）可将设备发放给员工：设置 from_employer 为目标员工 ID；</li>
 *     <li>员工可将已发放给自己的设备再发放给自己的访客：设置 visitor_id 为目标访客 ID。</li>
 * </ul>
 */
@Data
@TableName("nfc_device")
public class NfcDevice {

    /**
     * 主键 ID，数据库自增。
     */
    @TableId(value = "id", type = IdType.AUTO)
    private Long id;

    /**
     * 设备序列号 SN。
     */
    @TableField("sn")
    private String sn;

    /**
     * 设备 MAC 地址。
     */
    @TableField("mac")
    private String mac;

    /**
     * 访客 ID，关联 visitor_apply 表。
     */
    @TableField("visitor_id")
    private Long visitorId;

    /**
     * 员工 ID，关联 sys_staff 表，表示该设备由哪位员工持有/发出。
     */
    @TableField("from_employer")
    private Long fromEmployer;

    /**
     * 设备状态。
     */
    @TableField("status")
    private String status;

    /**
     * 有效期开始时间。
     */
    @TableField("start_time")
    private LocalDateTime startTime;

    /**
     * 有效期结束时间。
     */
    @TableField("end_time")
    private LocalDateTime endTime;

    /**
     * 上次连接信息。
     */
    @TableField("last_connect")
    private String lastConnect;

    /**
     * 上次读取信息。
     */
    @TableField("last_read")
    private String lastRead;
}
