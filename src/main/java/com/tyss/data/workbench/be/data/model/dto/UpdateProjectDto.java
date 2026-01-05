package com.tyss.data.workbench.be.data.model.dto;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class UpdateProjectDto {
    @Size(min = 5, max = 50, message = "Project name must be at least 5 characters to 50 characters")
    private String projectName;
    @Size(min = 5, max = 200, message = "Project name must be at least 5 characters to 200 characters")
    private String projectDescription;
}
