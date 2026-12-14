package com.pharmastock.dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter @Setter @NoArgsConstructor
public class PasswordForm {
    private String currentPassword;
    private String newPassword;
    private String confirmPassword;
}
