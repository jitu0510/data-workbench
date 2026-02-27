package com.tyss.data.workbench.be.service.impl;

import com.tyss.data.workbench.be.dao.ProjectDao;
import com.tyss.data.workbench.be.dao.UserDao;
import com.tyss.data.workbench.be.data.model.dto.ApiResponse;
import com.tyss.data.workbench.be.data.model.dto.CreateProjectDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateDataConnectionDto;
import com.tyss.data.workbench.be.data.model.dto.UpdateProjectDto;
import com.tyss.data.workbench.be.data.model.entities.DataConnection;
import com.tyss.data.workbench.be.data.model.entities.Project;
import com.tyss.data.workbench.be.data.model.entities.User;
import com.tyss.data.workbench.be.service.JDBCService;
import com.tyss.data.workbench.be.service.ProjectService;
import com.tyss.data.workbench.be.utils.Constants;
import com.tyss.data.workbench.be.utils.ResponseUtil;
import lombok.RequiredArgsConstructor;
import org.bson.Document;
import org.modelmapper.ModelMapper;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.*;

@Service
@RequiredArgsConstructor
public class ProjectServiceImpl implements ProjectService {

    private final UserDao userDao;

    private final ProjectDao projectDao;

    private final JDBCService jdbcService;

    private final MongoTemplate mongoTemplate;

    private final ModelMapper modelMapper;

    @Override
    public ResponseEntity<ApiResponse> findProjectById(String projectId) {
        return ResponseUtil.getOkResponse(projectDao.getProject(projectId));
    }

    @Override
    public ResponseEntity<ApiResponse> createProject(String adminEmail, CreateProjectDto createProjectDto) {
        User admin = userDao.findByEmail(adminEmail);
        if (((Constants.ADMIN).equals(admin.getRole()))) {
            Project project = Project.builder()
                    .projectId(UUID.randomUUID().toString())
                    .projectName(createProjectDto.getProjectName())
                    .projectDescription(createProjectDto.getProjectDescription())
                    .projectType(createProjectDto.getProjectType())
                    .build();
            project.setCreateEntity(admin.getUsername(), admin.getEmail());
            project.setModifiedEntity(admin.getUsername(), admin.getEmail());
            return ResponseUtil.getCreatedResponse(projectDao.createProject(project));
        } else
            return ResponseUtil.getBadRequestResponse("You're not an authorized person to create a project");
    }

    @Override
    public ResponseEntity<ApiResponse> deleteProject(String adminEmail, String projectId) {
        User admin = userDao.findByEmail(adminEmail);
        if (Constants.ADMIN.equals(admin.getRole())) {
            Project project = projectDao.getProject(projectId);
            if (Objects.nonNull(project)) {
                Query query = new Query(Criteria.where("projectsAllocated").is(projectId));
                List<User> users = mongoTemplate.find(query, User.class, "users");
                users.stream()
                        .peek(user -> {
                            Set<String> projectsAllocated = user.getProjectsAllocated();
                            projectsAllocated.removeIf(allocatedProjectId -> allocatedProjectId.equals(projectId));
                            user.setModifiedEntity(admin.getUsername(), adminEmail);
                        }).forEach(userDao::updateUser);
            }
            return ResponseUtil.getOkResponse(projectDao.deleteProject(project));
        }
        return ResponseUtil.getBadRequestResponse("Only ADMIN can perform this operation");
    }

    @Override
    public ResponseEntity<ApiResponse> updateProjectDetails(String adminEmail, String projectId, UpdateProjectDto updateProjectDto) {
        User admin = userDao.findByEmail(adminEmail);
        if (!((Constants.ADMIN).equals(admin.getRole())))
            return ResponseUtil.getBadRequestResponse("Only ADMIN can perform this operation");
        Project project = projectDao.getProject(projectId);
        modelMapper.map(updateProjectDto, project);
        project.setModifiedEntity(admin.getUsername(), adminEmail);
        return ResponseUtil.getOkResponse(projectDao.updateProject(project));
    }

    @Override
    public ResponseEntity<ApiResponse> updateDataConnection(String userEmail, String projectId, String connectionId, UpdateDataConnectionDto updateDataConnectionDto) {
        User user = userDao.findByEmail(userEmail);
        Project project = projectDao.getProject(projectId);

        Query query = new Query(Criteria.where("projectsAllocated").in(projectId));
        List<User> users = mongoTemplate.find(query, User.class, "users");

        if (Constants.ADMIN.equals(user.getRole()) || users.contains(user)) {
            Optional<DataConnection> dataConnectionOpt = project.getDataConnections().stream().filter(p -> p.getConnectionId().equals(connectionId)).findFirst();
            DataConnection dataConnection = null;
            if (dataConnectionOpt.isPresent())
                dataConnection = dataConnectionOpt.get();
            if (Objects.nonNull(dataConnection)) {
                Document driverBundle = mongoTemplate.findOne(new Query(Criteria.where("dbVendor").is(dataConnection.getSourceType())), Document.class, "database_drivers");
                project.getDataConnections().remove(dataConnection);
                modelMapper.map(updateDataConnectionDto, dataConnection);

                if (Objects.isNull(driverBundle))
                    return ResponseUtil.getBadRequestResponse("Source type or driver bundle not found");

                String urlFormat = driverBundle.getString("urlFormat")
                        .replace("host", dataConnection.getServer())
                        .replace("port", dataConnection.getPort().toString())
                        .replace("dbName", dataConnection.getDatabaseName());
                dataConnection.setUrl(urlFormat);
                dataConnection.setAdditionalProperties(updateDataConnectionDto.getAdditionalProperties());
                dataConnection.setSslConfiguration(updateDataConnectionDto.getSslConfiguration());

                if (jdbcService.testConnection(dataConnection)) {
                    Set<DataConnection> dataConnections = project.getDataConnections();
                    for (DataConnection dataConnectionIterate : dataConnections) {
                        if (dataConnectionIterate.getConnectionName().equals(dataConnection.getConnectionName()))
                            return ResponseUtil.getBadRequestResponse("Connection name is already there for the project");
                        if (dataConnectionIterate.getUrl().equals(dataConnection.getUrl()))
                            return ResponseUtil.getBadRequestResponse("Connection object is already there for the project with name " + dataConnectionIterate.getConnectionName());
                    }
                    project.getDataConnections().add(dataConnection);
                    project.setModifiedEntity(user.getUsername(), userEmail);
                    return ResponseUtil.getOkResponse(projectDao.updateProject(project));
                }
                return ResponseUtil.getBadRequestResponse("Connection Failed");
            }
            return ResponseUtil.getBadRequestResponse("Connection does not exist");
        }
        return ResponseUtil.getBadRequestResponse("Project is not associated with this user");
    }

    @Override
    public ResponseEntity<ApiResponse> getDataConnectionDetails(String projectId, String connectionId) {
        Project project = projectDao.getProject(projectId);
        Set<DataConnection> dataConnections = project.getDataConnections();
        DataConnection foundConnection = null;
        for(DataConnection dc : dataConnections){
            if(dc.getConnectionId().equals(connectionId)){
                foundConnection = dc;
            }
        }
        if(Objects.isNull(foundConnection))
            throw new RuntimeException("No Connection Found for connectionId: "+connectionId);
        return new ResponseEntity<>(new ApiResponse(HttpStatus.OK,200, foundConnection), HttpStatus.OK);
    }

    @Override
    public ResponseEntity<ApiResponse> addProjectToUser(String adminEmail, List<String> userEmails, String projectId) {
        User admin = userDao.findByEmail(adminEmail);
        if (!((Constants.ADMIN).equals(admin.getRole())))
            return ResponseUtil.getBadRequestResponse("Only ADMIN can perform this operation");
        Project project = projectDao.getProject(projectId);
        userEmails.stream()
                .map(userDao::findByEmail)
                .peek(user -> user.setModifiedEntity(admin.getUsername(), admin.getEmail()))
                .forEach(user -> {
                    project.setModifiedEntity(admin.getUsername(), admin.getEmail());
                    if (Objects.isNull(user.getProjectsAllocated()))
                        user.setProjectsAllocated(new HashSet<>());
                    user.getProjectsAllocated().add(project.getProjectId());

                    userDao.updateUser(user);
                    projectDao.updateProject(project);
                });

        return ResponseUtil.getCreatedResponse("Project added to the users " + userEmails + " successfully");
    }

    @Override
    public ResponseEntity<ApiResponse> updateProject(String projectId) {
        Project project = projectDao.getProject(projectId);
        if (Objects.nonNull(project))
            projectDao.updateProject(project);
        return ResponseUtil.getBadRequestResponse("Project not found");
    }

    @Override
    public ResponseEntity<ApiResponse> removeProjectFromUser(String adminEmail, String projectId, String userEmail) {
        User admin = userDao.findByEmail(adminEmail);
        if (!((Constants.ADMIN).equals(admin.getRole()))) {
            return ResponseUtil.getBadRequestResponse("Only ADMIN can perform this operation");
        }
        User user = userDao.findByEmail(userEmail);
        String projectToRemove = user.getProjectsAllocated().stream()
                .filter(project -> project.equals(projectId))
                .findFirst()
                .orElse(null);
        if (!Objects.isNull(projectToRemove)) {
            user.getProjectsAllocated().remove(projectToRemove);

            user.setModifiedEntity(admin.getUsername(), admin.getEmail());

            userDao.updateUser(user);

            return ResponseUtil.getOkResponse("Project de-allocated for the user");
        } else {
            return ResponseUtil.getBadRequestResponse("Project is not allocated for the user or check the project name");
        }
    }

    @Override
    public ResponseEntity<ApiResponse> addConnectionToProject(String email, String projectId, DataConnection dataConnection) {
        Document driverBundle = mongoTemplate.findOne(new Query(Criteria.where("dbVendor").is(dataConnection.getSourceType())), Document.class, "database_drivers");
        if (Objects.isNull(driverBundle))
            return ResponseUtil.getBadRequestResponse("Source type or driver bundle not found");
        String urlFormat = "";
        if("snowflake".equalsIgnoreCase(dataConnection.getSourceType())){
            urlFormat = driverBundle.getString("urlFormat")
                    .replace("accountIdentifier", dataConnection.getServer())
                    .replace("username", dataConnection.getUsername())
                    .replace("password", dataConnection.getPassword())
                    .replace("warehouse", dataConnection.getWarehouse())
                    .replace("database", dataConnection.getDatabaseName())
                    .replace("schema", dataConnection.getSchema());

        }else {
            urlFormat = driverBundle.getString("urlFormat")
                    .replace("host", dataConnection.getServer())
                    .replace("port", dataConnection.getPort().toString())
                    .replace("dbName", dataConnection.getDatabaseName());
        }
        dataConnection.setDriverClassName(driverBundle.getString("driverLocation"));
        dataConnection.setUrl(urlFormat);
        dataConnection.setConnectionId(UUID.randomUUID().toString());
        if (!jdbcService.testConnection(dataConnection)) {
            return ResponseUtil.getBadRequestResponse("Connection failed");
        }

        User user = userDao.findByEmail(email);

        if (Constants.ADMIN.equals(user.getRole()) || Objects.nonNull(user.getProjectsAllocated())) {
            if (Objects.nonNull(projectId)) {

                Project project = projectDao.getProject(projectId);

                if (Objects.isNull(project.getDataConnections())) {
                    project.setDataConnections(new HashSet<>());
                }

                if (!project.getDataConnections().isEmpty()) {
                    Set<DataConnection> dataConnections = project.getDataConnections();
                    for (DataConnection dataConnectionIterate : dataConnections) {
                        if (dataConnectionIterate.getConnectionName().equals(dataConnection.getConnectionName()))
                            return ResponseUtil.getBadRequestResponse("Connection name is already there for the project");
                        if (dataConnectionIterate.getUrl().equals(dataConnection.getUrl()))
                            return ResponseUtil.getBadRequestResponse("Connection object is already there for the project with name " + dataConnectionIterate.getConnectionName());
                    }
                }

                dataConnection.setCreateEntity(user.getUsername(), user.getEmail());
                dataConnection.setModifiedEntity(user.getUsername(), user.getEmail());

                project.getDataConnections().add(dataConnection);

                project.setModifiedEntity(user.getUsername(), user.getEmail());
                projectDao.updateProject(project);

                return ResponseUtil.getCreatedResponse("Connection added to project successfully");
            } else {
                return ResponseUtil.getBadRequestResponse("Project not found or you are not authorized to access it");
            }
        } else {
            return ResponseUtil.getBadRequestResponse("No projects allocated to this user");
        }

//        if (Objects.isNull(user.getProjectsAllocated()))
//            return ResponseUtil.getBadRequestResponse("No projects allocated to this user");

//        if (Objects.nonNull(projectId)) {
//
//            Project project = projectDao.getProject(projectId);
//
//            if (Objects.isNull(project.getDataConnections())) {
//                project.setDataConnections(new HashSet<>());
//            }
//
//            if (!project.getDataConnections().isEmpty()) {
//                Set<DataConnection> dataConnections = project.getDataConnections();
//                for (DataConnection dataConnectionIterate : dataConnections) {
//                    if (dataConnectionIterate.getConnectionName().equals(dataConnection.getConnectionName()))
//                        return ResponseUtil.getBadRequestResponse("Connection name is already there for the project");
//                    if (dataConnectionIterate.getUrl().equals(dataConnection.getUrl()))
//                        return ResponseUtil.getBadRequestResponse("Connection object is already there for the project with name " + dataConnectionIterate.getConnectionName());
//                }
//            }
//
//            dataConnection.setCreateEntity(user.getUsername(), user.getEmail());
//            dataConnection.setModifiedEntity(user.getUsername(), user.getEmail());
//
//            project.getDataConnections().add(dataConnection);
//
//            project.setModifiedEntity(user.getUsername(), user.getEmail());
//            projectDao.updateProject(project);
//
//            return ResponseUtil.getCreatedResponse("Connection added to project successfully");
//        } else {
//            return ResponseUtil.getBadRequestResponse("Project not found or you are not authorized to access it");
//        }
    }

    @Override
    public ResponseEntity<ApiResponse> removeConnectionFromProject(String userEmail, String projectId, String connectionId) {
        User user = userDao.findByEmail(userEmail);

        if (Objects.isNull(user)) {
            return ResponseUtil.getBadRequestResponse("Invalid user credentials");
        }

        if (Constants.ADMIN.equals(user.getRole())) {
            Project project = projectDao.getProject(projectId);
            Set<DataConnection> dataConnections = project.getDataConnections();
            dataConnections.stream().forEach(connection -> {
                if (connection.getConnectionId().equals(connectionId)) {
                    dataConnections.remove(connection);
                }
            });
            project.setDataConnections(dataConnections);
            projectDao.updateProject(project);
            return ResponseUtil.getOkResponse("Data connection removed from the project " + projectId);

        } else {
            if (Objects.isNull(user.getProjectsAllocated()) || user.getProjectsAllocated().isEmpty()) {
                return ResponseUtil.getBadRequestResponse("No projects allocated to the user");
            }

            String projectFound = user.getProjectsAllocated().stream()
                    .filter(p -> p.equals(projectId))
                    .findFirst()
                    .orElse(null);

            if (Objects.isNull(projectFound)) {
                return ResponseUtil.getBadRequestResponse("Project name doesn't found for the user");
            }

            Project project = projectDao.getProject(projectFound);

            if (Objects.isNull(project.getDataConnections()) || project.getDataConnections().isEmpty()) {
                return ResponseUtil.getBadRequestResponse("No data connections found for the project " + projectId);
            }

            DataConnection dataConnection = project.getDataConnections().stream()
                    .filter(dc -> dc.getConnectionId().equals(connectionId))
                    .findFirst()
                    .orElse(null);

            if (Objects.isNull(dataConnection)) {
                return ResponseUtil.getBadRequestResponse("Connection not found for the project " + projectId);
            }

            project.getDataConnections().remove(dataConnection);

            project.setModifiedEntity(user.getUsername(), user.getEmail());
            projectDao.updateProject(project);

            return ResponseUtil.getOkResponse("Data connection removed from the project " + projectId);
        }
    }

    @Override
    public ResponseEntity<ApiResponse> getDataConnections(String userEmail, String projectId) {
        User user = userDao.findByEmail(userEmail);
        if (Objects.isNull(user))
            return ResponseUtil.getBadRequestResponse("Invalid user credentials");
        if (user.getRole().equalsIgnoreCase(Constants.ADMIN)) {
            Project project = projectDao.getProject(projectId);
            return Objects.nonNull(project) ? ResponseUtil.getOkResponse(project.getDataConnections()) : ResponseUtil.getBadRequestResponse("Project details not found");
        } else if (Objects.isNull(user.getProjectsAllocated()) || user.getProjectsAllocated().isEmpty())
            return ResponseUtil.getBadRequestResponse("No projects allocated to the user");
        String projectFound = user.getProjectsAllocated().stream()
                .filter(p -> p.equals(projectId))
                .findFirst()
                .orElse(null);
        if (Objects.isNull(projectFound)) {
            return ResponseUtil.getBadRequestResponse("Project not found in the specified user");
        }
        Project project = projectDao.getProject(projectFound);
        return ResponseUtil.getOkResponse(project.getDataConnections());
    }

    @Override
    public ResponseEntity<ApiResponse> testConnection(DataConnection dataConnection) {
        Document driverBundle = mongoTemplate.findOne(new Query(Criteria.where("dbVendor").is(dataConnection.getSourceType())), Document.class, "database_drivers");
        if (Objects.isNull(driverBundle))
            return ResponseUtil.getBadRequestResponse("Source type or driver bundle not found");
        dataConnection.setDriverClassName(driverBundle.getString("driverLocation"));
        boolean result = jdbcService.testConnection(dataConnection);
        return result ? ResponseUtil.getOkResponse(true) : ResponseUtil.getBadRequestResponse(false);
    }

    private DataConnection getDataConnection(String email, String projectId, String connectionId) {
        User user = userDao.findByEmail(email);
        if (Constants.ADMIN.equals(user.getRole())) {
            Project project = projectDao.getProject(projectId);
            if (Objects.isNull(project.getDataConnections()) || project.getDataConnections().isEmpty()) {
                throw new IllegalArgumentException("No data connections found for the project " + projectId);
            }
            return project.getDataConnections().stream()
                    .filter(dc -> dc.getConnectionId().equals(connectionId))
                    .findFirst()
                    .orElse(null);
        }
        if (Objects.isNull(user) || Objects.isNull(user.getProjectsAllocated()) || user.getProjectsAllocated().isEmpty()) {
            throw new IllegalArgumentException("Invalid user credentials or no projects allocated to the user");
        }
        String projectFound = user.getProjectsAllocated().stream()
                .filter(p -> p.equals(projectId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Project " + projectId + " is not found for the user"));
        Project project = projectDao.getProject(projectFound);
        if (Objects.isNull(project.getDataConnections()) || project.getDataConnections().isEmpty()) {
            throw new IllegalArgumentException("No data connections found for the project " + projectId);
        }
        return project.getDataConnections().stream()
                .filter(dc -> dc.getConnectionId().equals(connectionId))
                .findFirst()
                .orElse(null);
    }

    @Override
    public ResponseEntity<ApiResponse> connectDB(String email, String projectId, String connectionId) {
        DataConnection dataConnection = getDataConnection(email, projectId, connectionId);
        if (Objects.nonNull(dataConnection))
            return ResponseUtil.getOkResponse(jdbcService.connectDatabase(dataConnection));
        else
            return ResponseUtil.getBadRequestResponse("Connection " + connectionId + " is not found for the project");
    }

    @Override
    public ResponseEntity<ApiResponse> getSchemas(String email, String projectId, String connectionId) {
        DataConnection dataConnection = getDataConnection(email, projectId, connectionId);
        jdbcService.connectDatabase(dataConnection);
        if (Objects.nonNull(dataConnection))
            return ResponseUtil.getOkResponse(jdbcService.getAllSchemas(connectionId));
        else
            return ResponseUtil.getBadRequestResponse("Connection " + connectionId + " is not found for the project");
    }

    @Override
    public ResponseEntity<ApiResponse> getTables(String email, String projectId, String connectionId, String schemaName, String dbName) {
        DataConnection dataConnection = getDataConnection(email, projectId, connectionId);
        if (Objects.nonNull(dataConnection))
            return ResponseUtil.getOkResponse(jdbcService.getAllTables(connectionId, schemaName, dbName));
        else
            return ResponseUtil.getBadRequestResponse("Connection " + connectionId + " is not found for the project");
    }

    @Override
    public ResponseEntity<ApiResponse> getColumns(String email, String projectId, String connectionId, String schemaName, String tableName) {
        DataConnection dataConnection = getDataConnection(email, projectId, connectionId);
        if (Objects.nonNull(dataConnection))
            return ResponseUtil.getOkResponse(jdbcService.getAllColumns(connectionId, schemaName, tableName));
        else
            return ResponseUtil.getBadRequestResponse("Connection " + connectionId + " is not found for the project");
    }

    @Override
    public ResponseEntity<ApiResponse> getAllProjects(String userEmail) {
        User genericUser = userDao.findByEmail(userEmail);
        return genericUser.getRole().equals(Constants.ADMIN) ? ResponseUtil.getOkResponse(projectDao.getAllProjects()) : ResponseUtil.getOkResponse(projects(genericUser.getProjectsAllocated()));
    }

    private List<Project> projects(Set<String> projectIds) {
        Query query = new Query(Criteria.where("projectId").in(projectIds));
        return mongoTemplate.find(query, Project.class, "projects");
    }
}