package com.secureshare.api.dto;

import com.secureshare.api.entity.Role;

public record UserResponse(String id, String username, Role role) {}