package com.example.javacustom.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class DatacenterServerDto {

    @NotBlank
    @Size(max = 150)
    private String name;

    @NotBlank
    @Size(max = 45)
    private String ipAddress;

    @NotBlank
    @Pattern(regexp = "PUBLIC|INTERNAL")
    private String networkType;

    private Long siteId;

    @Size(max = 1000)
    private String description;
}
