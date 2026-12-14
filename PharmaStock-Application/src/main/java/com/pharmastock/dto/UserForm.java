package com.pharmastock.dto;

import jakarta.validation.constraints.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class UserForm {
    private Long id;

    @NotBlank(message = "Full name is required")
    @Size(max = 100)
    private String fullName;

    @NotBlank(message = "Username is required")
    @Pattern(regexp = "^[A-Za-z0-9._-]{3,50}$", message = "3-50 characters: letters, digits, dot, dash or underscore")
    private String username;

    @NotBlank(message = "Email is required")
    @Email(message = "Enter a valid email")
    @Size(max = 100)
    private String email;

    @NotNull(message = "Select a role")
    private Long roleId;

    /** Required when creating a user; ignored when editing. */
    @Size(max = 72)
    private String password;

    private boolean active = true;
}
