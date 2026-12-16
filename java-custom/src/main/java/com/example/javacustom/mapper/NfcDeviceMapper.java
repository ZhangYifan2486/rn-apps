package com.example.javacustom.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.example.javacustom.entity.NfcDevice;
import org.apache.ibatis.annotations.Mapper;

/**
 * NFC 设备 Mapper。
 */
@Mapper
public interface NfcDeviceMapper extends BaseMapper<NfcDevice> {
}
