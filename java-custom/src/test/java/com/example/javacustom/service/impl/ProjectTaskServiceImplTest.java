package com.example.javacustom.service.impl;

import com.baomidou.mybatisplus.core.conditions.Wrapper;
import com.example.javacustom.entity.ProjectTaskMember;
import com.example.javacustom.entity.ProjectTask;
import com.example.javacustom.entity.SysStaff;
import com.example.javacustom.mapper.ProjectMapper;
import com.example.javacustom.mapper.ProjectTaskMapper;
import com.example.javacustom.mapper.ProjectTaskMemberMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import com.example.javacustom.service.ProjectTaskAuthorizationService;
import com.example.javacustom.support.BusinessException;
import com.example.javacustom.service.SysDictService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentMatchers;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import java.util.List;

@ExtendWith(MockitoExtension.class)
class ProjectTaskServiceImplTest {

    @Mock
    private ProjectMapper projectMapper;

    @Mock
    private ProjectTaskMapper taskMapper;

    @Mock
    private ProjectTaskMemberMapper memberMapper;

    @Mock
    private SysStaffMapper staffMapper;

    @Mock
    private ProjectTaskAuthorizationService authorizationService;

    @Mock
    private SysDictService sysDictService;

    private ProjectTaskServiceImpl taskService;

    @BeforeEach
    void setUp() {
        taskService = new ProjectTaskServiceImpl(
                taskMapper, memberMapper, staffMapper, authorizationService, sysDictService);
        ReflectionTestUtils.setField(taskService, "baseMapper", projectMapper);
    }

    @Test
    void refusesToCompleteParentWhileAnyChildIsNotCompleted() {
        ProjectTask parent = new ProjectTask();
        parent.setId(8L);
        parent.setStatus("IN_PROGRESS");
        when(taskMapper.selectById(8L)).thenReturn(parent);
        when(authorizationService.isAdmin("admin", "ADMIN")).thenReturn(true);
        when(taskMapper.selectCount(ArgumentMatchers.<Wrapper<ProjectTask>>any())).thenReturn(1L);

        assertThrows(BusinessException.class,
                () -> taskService.updateTaskStatus(8L, "COMPLETED", "admin", "ADMIN"));

        verify(taskMapper, never()).updateById(ArgumentMatchers.any(ProjectTask.class));
    }

    @Test
    void taskTreeDoesNotExposeSiblingTasksToStaffAssignedToOneChild() {
        ProjectTask parent = task(1L, null, 1L);
        ProjectTask assignedChild = task(2L, 1L, 2L);
        ProjectTask unrelatedSibling = task(3L, 1L, 3L);
        ProjectTaskMember membership = new ProjectTaskMember();
        membership.setTaskId(2L);
        membership.setStaffId(2L);
        SysStaff staff = new SysStaff();
        staff.setId(2L);

        when(taskMapper.selectById(1L)).thenReturn(parent);
        when(taskMapper.selectList(ArgumentMatchers.<Wrapper<ProjectTask>>any()))
                .thenReturn(List.of(parent, assignedChild, unrelatedSibling));
        when(authorizationService.isAdmin("staff", "STAFF")).thenReturn(false);
        when(authorizationService.requireStaff("staff")).thenReturn(staff);
        when(memberMapper.selectList(ArgumentMatchers.<Wrapper<ProjectTaskMember>>any()))
                .thenReturn(List.of(membership));

        ProjectTask result = taskService.getTaskTree(1L, "staff", "STAFF");

        assertEquals(1, result.getChildren().size());
        assertEquals(2L, result.getChildren().get(0).getId());
    }

    private ProjectTask task(Long id, Long parentId, Long ownerStaffId) {
        ProjectTask task = new ProjectTask();
        task.setId(id);
        task.setProjectId(5L);
        task.setParentId(parentId);
        task.setOwnerStaffId(ownerStaffId);
        return task;
    }
}
