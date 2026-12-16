package com.listajuegos.service;

import com.listajuegos.dto.*;
import com.listajuegos.entity.User;
import com.listajuegos.exception.ConflictException;
import com.listajuegos.exception.ResourceNotFoundException;
import com.listajuegos.repository.UserRepository;
import com.listajuegos.security.JwtTokenProvider;
import com.listajuegos.security.LoginAttemptService;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtTokenProvider jwtTokenProvider;
    private final LoginAttemptService loginAttemptService;

    /** Hash ficticio para igualar el tiempo de respuesta cuando el usuario no existe. */
    private volatile String dummyHash;

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        String username = request.username().trim();
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new ConflictException("El nombre de usuario ya está en uso");
        }
        if (userRepository.existsByEmailIgnoreCase(email)) {
            throw new ConflictException("Ya existe una cuenta con ese email");
        }
        User user = User.builder()
                .username(username)
                .email(email)
                .password(passwordEncoder.encode(request.password()))
                .build();
        try {
            user = userRepository.saveAndFlush(user);
        } catch (DataIntegrityViolationException e) {
            throw new ConflictException("El usuario o el email ya están registrados");
        }
        return issue(user);
    }

    public AuthResponse login(LoginRequest request, String clientIp) {
        String login = request.username().trim();
        loginAttemptService.checkAllowed(login, clientIp);
        Optional<User> user = userRepository.findByLogin(login);
        String hash = user.map(User::getPassword).orElseGet(this::dummyHash);
        boolean matches = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !matches) {
            loginAttemptService.recordFailure(login, clientIp);
            throw new BadCredentialsException("bad credentials");
        }
        loginAttemptService.recordSuccess(login);
        return issue(user.get());
    }

    @Transactional(readOnly = true)
    public UserResponse me(Long userId) {
        return userRepository.findById(userId).map(Mappers::toUser)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public boolean exists(Long userId) {
        return userRepository.existsById(userId);
    }

    private String dummyHash() {
        if (dummyHash == null) {
            dummyHash = passwordEncoder.encode(java.util.UUID.randomUUID().toString());
        }
        return dummyHash;
    }

    private AuthResponse issue(User user) {
        String token = jwtTokenProvider.generateToken(user.getId(), user.getUsername());
        return new AuthResponse(Mappers.toUser(user), token,
                Times.nowUtc().plus(jwtTokenProvider.getExpiration()).atOffset(java.time.ZoneOffset.UTC));
    }
}
