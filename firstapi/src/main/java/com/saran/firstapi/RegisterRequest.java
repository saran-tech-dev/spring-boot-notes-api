package com.saran.firstapi;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message ="Username cannot be blank")
        @Size(min = 3, max= 30, message = "Username must be betweeen 3 and 30 characters")
        String username,

        @NotBlank(message = "Password cannot be blank")
        @Size(min=6, message = "Password must be at least 6 characters")
        String password
) {
}
