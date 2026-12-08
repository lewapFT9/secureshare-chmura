package com.secureshare.api.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AuthRequest(
        @NotBlank(message = "Nazwa użytkownika jest wymagana")
        String username,
        @NotBlank(message = "Hasło jest wymagane")
        @Size(min = 6, message = "Hasło musi mieć co najmniej 6 znaków")
        String password
) {}