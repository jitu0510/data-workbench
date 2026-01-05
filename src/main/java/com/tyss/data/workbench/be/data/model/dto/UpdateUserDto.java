package com.tyss.data.workbench.be.data.model.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class UpdateUserDto {
    @Email(message = "Email should be valid")
    private String email;
    @Size(min = 9, max=16, message = "Password length must be at least 9 to 16 characters")
    @Pattern.List({
            @Pattern(regexp = ".*[A-Z].*", message = "Password must contain at least one uppercase letter"),
            @Pattern(regexp = ".*[a-z].*", message = "Password must contain at least one lowercase letter"),
            @Pattern(regexp = ".*\\d.*", message = "Password must contain at least one digit"),
            @Pattern(regexp = ".*[@$].*", message = "Password must contain at least one of '@' or '$'")
    })
    private String password;
    @Pattern(regexp = "[^0-9]*", message = "Username must not contain numbers")
    private String username;
    private String phoneNumber;
}
