package com.tyss.data.workbench.be.data.model.entities;

import lombok.Builder;
import lombok.Data;
import lombok.EqualsAndHashCode;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

import java.util.Set;

@EqualsAndHashCode(callSuper = true)
@Document("users")
@Data
@Builder
public class User extends BaseEntity {

    @Id
    private String userId;
    private String username;
    private String email;
    private String password;
    private String role;
    private String phoneNumber;
    private Set<String> projectsAllocated; //add projectIds

}
