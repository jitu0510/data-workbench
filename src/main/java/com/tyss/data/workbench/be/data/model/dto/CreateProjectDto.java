package com.tyss.data.workbench.be.data.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CreateProjectDto {
    @NotNull(message = "Project name cannot be null")
    @NotBlank(message = "Project name cannot be blank")
    @Size(min = 5, max = 50, message = "Project name must be at least 5 characters to 50 characters")
    private String projectName;

    @NotBlank(message = "Project name cannot be blank")
    @NotNull(message = "Project description cannot be null")
    @Size(min = 20, max = 200, message = "Project description must be at least 20 characters to 200 characters")
    private String projectDescription;

    @NotBlank(message = "Project name cannot be blank")
    @NotNull(message = "Project type cannot be null")
    @Pattern(regexp = "^(Migration Testing|ETL Testing)$", message = "Project type must be either Migration Testing or ETL Testing")
    private String projectType;
}
