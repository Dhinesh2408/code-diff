package com.projectdiffer.api;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.projectdiffer.security.JwtService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final Map<String, String> users = new ConcurrentHashMap<>();
    private final JwtService jwt = new JwtService("bXktdmVyeS1sb25nLXN1cGVyLXNlY3JldC1iYXNlNjQ=", 24L * 60 * 60 * 1000);

    public record AuthBody(@JsonProperty("username") String username, @JsonProperty("password") String password) {}

    @PostMapping("/signup")
    public ResponseEntity<?> signup(@RequestBody AuthBody body) {
        if (body.username() == null || body.password() == null || body.username().isBlank() || body.password().isBlank()) {
            return ResponseEntity.badRequest().body(Map.of("error", "username and password required"));
        }
        if (users.putIfAbsent(body.username(), body.password()) != null) {
            return ResponseEntity.status(409).body(Map.of("error", "user exists"));
        }
        String token = jwt.generate(body.username());
        return ResponseEntity.ok(Map.of("token", token));
    }

    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody AuthBody body) {
        String pwd = users.get(body.username());
        if (pwd == null || !pwd.equals(body.password())) {
            return ResponseEntity.status(401).body(Map.of("error", "invalid credentials"));
        }
        String token = jwt.generate(body.username());
        return ResponseEntity.ok(Map.of("token", token));
    }
}


