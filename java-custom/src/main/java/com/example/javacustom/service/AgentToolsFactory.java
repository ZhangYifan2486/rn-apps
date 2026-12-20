package com.example.javacustom.service;

import com.example.javacustom.mapper.AttendanceRecordMapper;
import com.example.javacustom.mapper.LeaveRecordMapper;
import com.example.javacustom.mapper.ProjectTaskMapper;
import com.example.javacustom.mapper.ProjectTaskMemberMapper;
import com.example.javacustom.mapper.ReimbursementRecordMapper;
import com.example.javacustom.mapper.SysStaffMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 为每次对话创建绑定当前登录用户身份的 {@link AgentTools} 实例。
 */
@Component
@RequiredArgsConstructor
public class AgentToolsFactory {

    private final AgentBusinessService business;
    private final AgentAccessService accessService;
    private final AgentPreviewService previewService;
    private final DatacenterService datacenterService;
    private final VisitFormService visitFormService;
    private final EmployeeManagementService employeeManagementService;
    private final ProjectTaskService projectTaskService;
    private final PropertyAssetService propertyAssetService;
    private final PropertyAuthorizationService propertyAuthorizationService;
    private final ProjectTaskMapper projectTaskMapper;
    private final ProjectTaskMemberMapper projectTaskMemberMapper;
    private final AttendanceRecordMapper attendanceRecordMapper;
    private final LeaveRecordMapper leaveRecordMapper;
    private final ReimbursementRecordMapper reimbursementRecordMapper;
    private final SysStaffMapper staffMapper;

    public AgentTools create(AgentPermissions.Scope scope, String conversationId) {
        return new AgentTools(
                scope, business, scope.username(), scope.userType(),
                conversationId,
                accessService,
                previewService,
                datacenterService,
                visitFormService,
                employeeManagementService,
                projectTaskService,
                propertyAssetService,
                propertyAuthorizationService,
                projectTaskMapper,
                projectTaskMemberMapper,
                attendanceRecordMapper,
                leaveRecordMapper,
                reimbursementRecordMapper,
                staffMapper);
    }
}
