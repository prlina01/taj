package com.wholesale.platform.dto;

import lombok.*;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class LoginResponse {
    private String token;
    private String username;
    private String role;
    private boolean mustChangePassword;
    private Long userId;
    private String firstName;
    private String lastName;
    private String profileImagePath;
}
