package com.wholesale.platform.controller;

import com.wholesale.platform.security.JwtTokenProvider;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/uploads")
@RequiredArgsConstructor
public class UploadAccessController {

    private final JwtTokenProvider jwtTokenProvider;

    @GetMapping("/authorize")
    public ResponseEntity<Void> authorize(
            @RequestHeader(name = "X-Original-URI", required = false) String originalUri,
            @RequestHeader(name = "Authorization", required = false) String authorization,
            @RequestParam(name = "access_token", required = false) String accessToken) {

        String token = null;
        if (authorization != null && authorization.startsWith("Bearer ")) {
            token = authorization.substring(7);
        }

        if (!StringUtils.hasText(token) && accessToken != null && !accessToken.isBlank()) {
            token = accessToken;
        }

        if (!StringUtils.hasText(token) && StringUtils.hasText(originalUri)) {
            token = UriComponentsBuilder.fromUriString(originalUri)
                    .build()
                    .getQueryParams()
                    .getFirst("access_token");
        }

        if (!StringUtils.hasText(token) || !jwtTokenProvider.validateToken(token)) {
            return ResponseEntity.status(401).build();
        }

        if (originalUri == null || !originalUri.startsWith("/uploads/")) {
            return ResponseEntity.status(403).build();
        }

        String normalized = originalUri.replace("\\", "/");
        if (normalized.contains("..")) {
            return ResponseEntity.status(403).build();
        }

        return ResponseEntity.ok().build();
    }
}
