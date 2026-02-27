package com.tyss.data.workbench.be.service;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.CreateProjectDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateDataConnectionDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateProjectDto;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import org.springframework.http.ResponseEntity;

import java.util.List;

public interface ProjectService {

    ResponseEntity<ApiResponse> findProjectById(String projectId);

    ResponseEntity<ApiResponse> addProjectToUser(String email, List<String> userEmails, String projectId);

    ResponseEntity<ApiResponse> createProject(String adminEmail, CreateProjectDto createProjectDto);

    ResponseEntity<ApiResponse> updateProject(String projectId);

    ResponseEntity<ApiResponse> addConnectionToProject(String email, String projectId, DataConnection dataConnection);

    ResponseEntity<ApiResponse> connectDB(String email, String projectId, String connectionId);

    ResponseEntity<ApiResponse> getSchemas(String email, String projectId, String connectionId);

    ResponseEntity<ApiResponse> getTables(String email, String projectId, String connectionId, String schemaName, String dbName);

    ResponseEntity<ApiResponse> getColumns(String email, String projectId, String connectionId, String schemaName, String tableName);

    ResponseEntity<ApiResponse> getAllProjects(String userEmail);

    ResponseEntity<ApiResponse> removeProjectFromUser(String adminEmail, String projectId, String userEmail);

    ResponseEntity<ApiResponse> removeConnectionFromProject(String userEmail, String projectId, String connectionId);

    ResponseEntity<ApiResponse> getDataConnections(String userEmail, String projectId);

    ResponseEntity<ApiResponse> testConnection(DataConnection dataConnection);

    ResponseEntity<ApiResponse> deleteProject(String adminEmail, String projectId);

    ResponseEntity<ApiResponse> updateProjectDetails(String adminEmail, String projectId, UpdateProjectDto updateProjectDto);

    ResponseEntity<ApiResponse> updateDataConnection(String userEmail, String projectId, String connectionId, UpdateDataConnectionDto updateDataConnectionDto);

    ResponseEntity<ApiResponse> getDataConnectionDetails(String projectId, String connectionId);
}

