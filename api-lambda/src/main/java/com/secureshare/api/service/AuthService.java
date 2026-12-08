package com.secureshare.api.service;

import com.secureshare.api.dto.CurrentUserResponse;
import com.secureshare.api.entity.Role;
import com.secureshare.api.entity.User;
import com.secureshare.api.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public AuthService(UserRepository userRepository, PasswordEncoder passwordEncoder, JwtService jwtService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    public String register(String username, String rawPassword) {
        if (userRepository.existsByUsername(username)) {
            throw new IllegalArgumentException("Użytkownik o takiej nazwie już istnieje.");
        }

        User newUser = new User(username, passwordEncoder.encode(rawPassword), Role.USER);
        userRepository.save(newUser);
        return "Zarejestrowano pomyślnie użytkownika: " + username;
    }

    public String login(String username, String rawPassword) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Nieprawidłowy login lub hasło."));

        if (!passwordEncoder.matches(rawPassword, user.getPasswordHash())) {
            throw new IllegalArgumentException("Nieprawidłowy login lub hasło.");
        }
        return jwtService.generateToken(user);
    }

    public CurrentUserResponse getCurrentUserInfo(String username) {
        User user = userRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Nie znaleziono użytkownika: " + username));
        return new CurrentUserResponse(user.getUsername(), user.getRole().name());
    }
}