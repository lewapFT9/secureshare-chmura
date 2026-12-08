package com.secureshare.api.dto;

import com.secureshare.api.entity.Role;
import jakarta.validation.constraints.NotNull;

public record RoleUpdateRequest(@NotNull Role newRole) {}