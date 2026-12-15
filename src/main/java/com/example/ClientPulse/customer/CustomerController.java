package com.example.ClientPulse.customer;

import com.example.ClientPulse.security.AuthenticatedUser;
import com.example.ClientPulse.user.Role;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    /**
     * Minimal protected endpoint used to verify bearer-token authentication.
     */
    @GetMapping("/ping")
    public ResponseEntity<PingResponse> ping(Authentication authentication) {
        AuthenticatedUser user = (AuthenticatedUser) authentication.getPrincipal();
        return ResponseEntity.ok(new PingResponse("ok", user.id(), user.email(), user.role()));
    }

    public record PingResponse(String status, UUID userId, String email, Role role) {
    }
}
