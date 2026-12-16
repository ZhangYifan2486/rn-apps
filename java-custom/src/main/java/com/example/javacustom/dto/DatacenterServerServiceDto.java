package com.example.javacustom.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DatacenterServerServiceDto {

    @NotBlank
    @Size(max = 120)
    private String name;

    @NotNull
    @Min(1)
    @Max(65535)
    private Integer port;

    @Size(max = 500)
    private String description;

    private Integer sortOrder;
}
