package com.tyss.data.workbench.be.controller;

import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.CreateProjectDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateDataConnectionDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateProjectDto;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.service.ProjectService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping(value = "/projects")
@RequiredArgsConstructor
@Validated
public class ProjectController {
    private final ProjectService projectService;

    @GetMapping("/project")
    public ResponseEntity<ApiResponse> findProjectById(@NotNull(message = "Project id cannot be null") @NotBlank(message = "Project id cannot be blank") @RequestParam String projectId) {
        return projectService.findProjectById(projectId);
    }

    @PostMapping("/create")
    public ResponseEntity<ApiResponse> createProject(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail, @Valid @RequestBody CreateProjectDto createProjectDto) {
        return projectService.createProject(adminEmail, createProjectDto);
    }

    @DeleteMapping("/deleteProject")
    public ResponseEntity<ApiResponse> deleteProject(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @NotNull(message = "Project id cannot be null") @NotBlank(message = "Project id cannot be blank") @RequestParam String projectId) {
        return projectService.deleteProject(adminEmail, projectId);
    }

    @PostMapping("/addProjectToUser")
    public ResponseEntity<ApiResponse> addProjectToUser(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @NotNull @RequestParam String projectId,
            @NotNull @RequestBody List<String> userEmails) {
        return projectService.addProjectToUser(adminEmail, userEmails, projectId);
    }

    @PutMapping("/removeProjectFromUser")
    public ResponseEntity<ApiResponse> removeProjectFromUser(
            @NotNull(message = "Admin email cannot be null") @NotBlank(message = "Admin email cannot be blank") @Email @RequestParam String adminEmail,
            @NotNull(message = "Project id cannot be null") @NotBlank(message = "Project id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail
    ) {
        return projectService.removeProjectFromUser(adminEmail, projectId, userEmail);
    }

    @PostMapping("/test")
    public ResponseEntity<ApiResponse> testConnection(@RequestBody DataConnection dataConnection) {
        System.out.println("Called");
        return projectService.testConnection(dataConnection);
    }

    @PostMapping("/addConnection")
    public ResponseEntity<ApiResponse> addConnectionToProject(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String email,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @RequestBody DataConnection dataConnection
    ) {
        return projectService.addConnectionToProject(email, projectId, dataConnection);
    }

    @DeleteMapping("/removeConnection")
    public ResponseEntity<ApiResponse> removeConnectionFromProject(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "Connection Id cannot be null") @NotBlank(message = "Connection Id cannot be blank") @RequestParam String connectionId) {
        return projectService.removeConnectionFromProject(userEmail, projectId, connectionId);
    }

    @PostMapping("/connect")
    public ResponseEntity<ApiResponse> connectDB(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String email,
            @NotNull @RequestBody Map<String, String> connectionDetails) {
        return projectService.connectDB(email, connectionDetails.get("projectId"), connectionDetails.get("connectionId"));
    }

    @GetMapping("/getSchemas")
    public ResponseEntity<ApiResponse> getSchemas(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String email,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "Connection Id cannot be null") @NotBlank(message = "Connection Id cannot be blank") @RequestParam String connectionId) {
        return projectService.getSchemas(email, projectId, connectionId);
    }

    @GetMapping("/getTables")
    public ResponseEntity<ApiResponse> getTables(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String email,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "Connection Id cannot be null") @NotBlank(message = "Connection Id cannot be blank") @RequestParam String connectionId,
            @NotNull(message = "Schema name cannot be null") @NotBlank(message = "Schema name cannot be blank") @RequestParam String schemaName,
            @RequestParam(required = false) String dbName                    ) {
        return projectService.getTables(email, projectId, connectionId, schemaName, dbName);
    }

    @GetMapping("/getColumns")
    public ResponseEntity<ApiResponse> getColumns(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String email,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "Connection Id cannot be null") @NotBlank(message = "Connection Id cannot be blank") @RequestParam String connectionId,
            @NotNull(message = "Schema name cannot be null") @NotBlank(message = "Schema name cannot be blank") @RequestParam String schemaName,
            @NotNull(message = "Table name cannot be null") @NotBlank(message = "Table name cannot be blank") @RequestParam String tableName) {
        return projectService.getColumns(email, projectId, connectionId, schemaName, tableName);
    }

    @GetMapping("/getAllProjects")
    public ResponseEntity<ApiResponse> getAllProjects(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail) {
        System.out.println("GetAllProjectsCalled");
        return projectService.getAllProjects(userEmail);
    }

    @GetMapping("/getDataConnections")
    public ResponseEntity<ApiResponse> getDataConnections(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId) {
        return projectService.getDataConnections(userEmail, projectId);
    }

    @PutMapping("/updateProject")
    public ResponseEntity<ApiResponse> updateProject(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String adminEmail,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @Valid @RequestBody UpdateProjectDto updateProjectDto) {
        return projectService.updateProjectDetails(adminEmail, projectId, updateProjectDto);
    }

    @PutMapping("/updateDataConnection")
    public ResponseEntity<ApiResponse> updateDataConnection(
            @NotNull(message = "User email cannot be null") @NotBlank(message = "User email cannot be blank") @Email @RequestParam String userEmail,
            @NotNull(message = "Project Id cannot be null") @NotBlank(message = "Project Id cannot be blank") @RequestParam String projectId,
            @NotNull(message = "Connection Id cannot be null") @NotBlank(message = "Connection Id cannot be blank") @RequestParam String connectionId,
            @RequestBody UpdateDataConnectionDto updateDataConnectionDto) {
        return projectService.updateDataConnection(userEmail, projectId, connectionId, updateDataConnectionDto);
    }

    @GetMapping("/data-connection")
    public ResponseEntity<ApiResponse> getDataConnectionDetails(@RequestParam("projectId") String projectId, @RequestParam("connectionId") String connectionId){
        return projectService.getDataConnectionDetails(projectId, connectionId);
    }

}