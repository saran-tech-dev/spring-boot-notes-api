package com.saran.firstapi;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService){
        this.authService= authService;
    }

    @PostMapping("/register")
    public ResponseEntity<Map<String,String>> register(@Valid @RequestBody RegisterRequest request){
        if(authService.usernameExists(request.username())){
            return ResponseEntity.status(HttpStatus.CONFLICT)
                    .body(Map.of("error", "Username is already taken"));
        }

        AppUser savedUser = authService.registeruser(request);

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(Map.of(
                        "message","User registered Successfully",
                        "username", savedUser.getUsername(),
                        "role",savedUser.getRole()
                ));
    }
}
