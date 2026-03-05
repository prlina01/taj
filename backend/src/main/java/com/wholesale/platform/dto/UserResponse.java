package com.wholesale.platform.dto;

import lombok.*;
import java.time.LocalDateTime;

@Getter @Setter
@NoArgsConstructor @AllArgsConstructor
@Builder
public class UserResponse {
    private Long id;
    private String username;
    private String firstName;
    private String lastName;
    private String email;
    private String role;
    private String profileImagePath;
    private boolean active;
    private boolean blocked;
    private LocalDateTime createdAt;
}
