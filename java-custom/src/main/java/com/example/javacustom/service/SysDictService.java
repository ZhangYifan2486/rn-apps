package com.example.javacustom.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.spring.service.IService;
import com.example.javacustom.dto.SysDictDto;
import com.example.javacustom.entity.SysDict;

import java.time.LocalTime;

/**
 * 系统字典 Service 接口。
 */
public interface SysDictService extends IService<SysDict> {

    /** 字典键：上班时间 */
    String KEY_WORK_START_TIME = "work_start_time";

    /** 字典键：下班时间 */
    String KEY_WORK_END_TIME = "work_end_time";

    /** 字典键：事务管理当前选中的项目 ID */
    String KEY_TASK_CURRENT_PROJECT = "task_current_project_id";

    /** 字典键：待办分类（数组类型字典） */
    String KEY_TODO_CATEGORY = "todo_category";

    /** 字典值类型：文本 */
    String TYPE_TEXT = "TEXT";

    /** 字典值类型：对象（可嵌套一层对象） */
    String TYPE_OBJECT = "OBJECT";

    /** 字典值类型：数组 */
    String TYPE_ARRAY = "ARRAY";

    /**
     * 分页查询字典项（支持按字典键/名称/值关键字模糊搜索）。
     *
     * @param current 页码
     * @param size    每页条数
     * @param keyword 关键字，可为空
     * @return 分页结果
     */
    IPage<SysDict> queryPage(long current, long size, String keyword);

    /**
     * 根据 ID 查询字典项。
     *
     * @param id 主键 ID
     * @return 字典项
     */
    SysDict findById(Long id);

    /**
     * 新增字典项。
     *
     * @param dto 字典信息
     * @return 新字典项
     */
    SysDict create(SysDictDto dto);

    /**
     * 更新字典项。
     *
     * @param id  主键 ID
     * @param dto 字典信息
     * @return 更新后的字典项
     */
    SysDict update(Long id, SysDictDto dto);

    /**
     * 删除字典项。
     *
     * @param id 主键 ID
     */
    void delete(Long id);

    /**
     * 获取上班时间（字典 work_start_time），未配置或非法时返回默认 08:00。
     *
     * @return 上班时间
     */
    LocalTime getWorkStartTime();

    /**
     * 获取下班时间（字典 work_end_time），未配置或非法时返回默认 17:00。
     *
     * @return 下班时间
     */
    LocalTime getWorkEndTime();
}
