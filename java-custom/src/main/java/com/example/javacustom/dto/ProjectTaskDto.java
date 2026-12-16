package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class ProjectTaskDto {

    @NotNull
    private Long projectId;

    private Long parentId;

    private String relationType;

    @NotBlank
    private String name;

    private String detail;

    private String description;

    private Long ownerStaffId;

    private List<Long> participantStaffIds;

    private LocalDate startDate;

    private LocalDate endDate;

    private String status;
}
