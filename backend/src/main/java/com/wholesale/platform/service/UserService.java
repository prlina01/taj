package com.wholesale.platform.service;

import com.wholesale.platform.dto.*;
import com.wholesale.platform.entity.Role;
import com.wholesale.platform.entity.User;
import com.wholesale.platform.repository.UserRepository;
import com.wholesale.platform.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class UserService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final FileStorageService fileStorageService;

    @Value("${app.admin.password-file}")
    private String adminPasswordFile;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        User user = userRepository.findByUsername(request.getUsername())
                .orElseThrow(() -> new RuntimeException("Invalid credentials"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPassword())) {
            throw new RuntimeException("Invalid credentials");
        }

        if (user.isBlocked()) {
            throw new RuntimeException("Account is blocked");
        }

        if (!user.isActive()) {
            throw new RuntimeException("Account is not active");
        }

        String token = jwtTokenProvider.generateToken(user.getUsername(), user.getRole().name());

        return LoginResponse.builder()
                .token(token)
                .username(user.getUsername())
                .role(user.getRole().name())
                .mustChangePassword(user.isMustChangePassword())
                .userId(user.getId())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .profileImagePath(user.getProfileImagePath())
                .build();
    }

    @Transactional
    public void changePassword(String username, ChangePasswordRequest request) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("User not found"));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPassword())) {
            throw new RuntimeException("Current password is incorrect");
        }

        user.setPassword(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);
    }

    @Transactional
    public UserResponse createManager(CreateManagerRequest request, MultipartFile profileImage) {
        if (userRepository.existsByUsername(request.getUsername())) {
            throw new RuntimeException("Username already exists");
        }
        if (userRepository.existsByEmail(request.getEmail())) {
            throw new RuntimeException("Email already exists");
        }
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new RuntimeException("Password and confirm password do not match");
        }

        String imagePath = null;
        if (profileImage != null && !profileImage.isEmpty()) {
            imagePath = fileStorageService.storeFile(profileImage, "profiles");
        }

        User manager = User.builder()
                .username(request.getUsername())
                .password(passwordEncoder.encode(request.getPassword()))
                .firstName(request.getFirstName())
                .lastName(request.getLastName())
                .email(request.getEmail())
                .role(Role.MANAGER)
                .profileImagePath(imagePath)
                .mustChangePassword(true)
                .active(true)
                .blocked(false)
                .build();

        manager = userRepository.save(manager);

        return toUserResponse(manager);
    }

    @Transactional(readOnly = true)
    public Page<UserResponse> getManagers(String search, Pageable pageable) {
        List<Role> managerRoles = List.of(Role.MANAGER, Role.SUPER_MANAGER);
        String normalizedSearch = search == null ? "" : search.trim();

        log.info("Loading managers with search='{}', page={}, size={}",
                normalizedSearch, pageable.getPageNumber(), pageable.getPageSize());

        Page<User> users = userRepository.searchByRoles(normalizedSearch, managerRoles, pageable);

        log.info("Loaded {} managers (totalElements={})",
                users.getNumberOfElements(), users.getTotalElements());

        return users.map(this::toUserResponse);
    }

    @Transactional
    public void blockManager(Long managerId) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new RuntimeException("Manager not found"));

        if (manager.getRole() == Role.SUPER_MANAGER) {
            throw new RuntimeException("Cannot block super manager");
        }

        manager.setBlocked(true);
        userRepository.save(manager);
    }

    @Transactional
    public void unblockManager(Long managerId) {
        User manager = userRepository.findById(managerId)
                .orElseThrow(() -> new RuntimeException("Manager not found"));

        manager.setBlocked(false);
        userRepository.save(manager);
    }

    private UserResponse toUserResponse(User user) {
        return UserResponse.builder()
                .id(user.getId())
                .username(user.getUsername())
                .firstName(user.getFirstName())
                .lastName(user.getLastName())
                .email(user.getEmail())
                .role(user.getRole().name())
                .profileImagePath(user.getProfileImagePath())
                .active(user.isActive())
                .blocked(user.isBlocked())
                .createdAt(user.getCreatedAt())
                .build();
    }
}
