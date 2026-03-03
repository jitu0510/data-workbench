package com.tyss.data.workbench.be.data.model.dto;

import jakarta.validation.constraints.*;
import lombok.Data;

@Data
public class SignUpDto {
    @NotNull(message = "Username cannot be null")
    @NotBlank(message = "Username cannot be blank")
    @Pattern(regexp = "[^0-9]*", message = "Username must not contain numbers")
    private String username;

    @NotNull(message = "Phone number cannot be null")
    @NotBlank(message = "Phone number cannot be blank")
    private String phoneNumber;

    @NotNull(message = "Email cannot be null")
    @NotBlank(message = "Email cannot be blank")
    @Email(message = "Email should be valid")
    private String email;

    @NotNull(message = "Password cannot be null")
    @NotBlank(message = "Password cannot be blank")
//    @Size(min = 9, max=16, message = "Password length must be at least 9 to 16 characters")
//    @Pattern.List({
//            @Pattern(regexp = ".*[A-Z].*", message = "Password must contain at least one uppercase letter"),
//            @Pattern(regexp = ".*[a-z].*", message = "Password must contain at least one lowercase letter"),
//            @Pattern(regexp = ".*\\d.*", message = "Password must contain at least one digit"),
//            @Pattern(regexp = ".*[@$].*", message = "Password must contain at least one of '@' or '$'")
//    })
    private String password;

    @NotNull(message = "Role cannot be null")
    @NotBlank(message = "Role cannot be blank")
    @Pattern(regexp = "^(USER|ADMIN)$", message = "Role must be either USER or ADMIN")
    private String role;
}
