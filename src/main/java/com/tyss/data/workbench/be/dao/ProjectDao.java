package com.tyss.data.workbench.be.dao;

import com.tyss.data.workbench.be.data.model.entities.Project;

import java.util.List;

public interface ProjectDao {
    Project createProject(Project project);
    Project getProject(String projectId);
    Project updateProject(Project project);
    List<Project> getAllProjects();
    String deleteProject(Project project);
}
