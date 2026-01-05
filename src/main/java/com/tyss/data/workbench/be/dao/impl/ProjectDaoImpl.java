package com.tyss.data.workbench.be.dao.impl;

import com.tyss.data.workbench.be.dao.ProjectDao;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.repository.ProjectRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.NoSuchElementException;

@Repository
@RequiredArgsConstructor
public class ProjectDaoImpl implements ProjectDao {

    private final ProjectRepository projectRepository;

    public Project createProject(Project project){
        return projectRepository.save(project);
    }

    public Project getProject(String projectId){
        return projectRepository.findById(projectId).orElseThrow(() -> new NoSuchElementException("Project with id "+projectId+" not found"));
    }

    public Project updateProject(Project project){
        return projectRepository.save(project);
    }

    public List<Project> getAllProjects(){
        return projectRepository.findAll();
    }

    public String deleteProject(Project project) {
        projectRepository.delete(project);
        return "Project "+ project.getProjectId() + " deleted successfully";
    }

}
