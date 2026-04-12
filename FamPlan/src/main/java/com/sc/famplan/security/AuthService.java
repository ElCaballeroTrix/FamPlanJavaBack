package com.sc.famplan.security;

import com.sc.famplan.entity.User;
import com.sc.famplan.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public class AuthService {
    private final UserRepository userRepository;
    private final JwtService jwtService;
    private final TotpService totpService;
    private final PasswordEncoder passwordEncoder;

    public AuthService(UserRepository userRepository,
                       JwtService jwtService,
                       TotpService totpService,
                       PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.jwtService = jwtService;
        this.totpService = totpService;
        this.passwordEncoder = passwordEncoder;
    }

    public RegistrationResponse register(String name, String email, String password) {
        validateRegistrationInput(name, email, password);
        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.findByEmail(normalizedEmail).isPresent()) {
            throw new IllegalArgumentException("Email is already registered");
        }

        TotpService.TotpSetup totpSetup = totpService.generateSetupForAccount(normalizedEmail);

        User user = new User();
        user.setName(name.trim());
        user.setEmail(normalizedEmail);
        user.setPassword(passwordEncoder.encode(password));
        user.setTotpSecret(totpSetup.secret());

        userRepository.save(user);
        return new RegistrationResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                totpSetup.secret(),
                totpSetup.otpAuthUrl(),
                totpSetup.qrCodeDataUrl()
        );
    }

    public String login(String email, String password, String code) {
        if (email == null || email.isBlank() || password == null || password.isBlank() || code == null || code.isBlank()) {
            throw new IllegalArgumentException("Email, password, and TOTP code are required");
        }

        User user = userRepository.findByEmail(email.trim().toLowerCase())
                .orElseThrow(() -> new SecurityException("Invalid credentials"));

        if (!passwordEncoder.matches(password, user.getPassword())) {
            throw new SecurityException("Invalid credentials");
        }

        if (!totpService.verifyCode(user.getTotpSecret(), code)) {
            throw new SecurityException("Invalid TOTP");
        }

        return jwtService.generateToken(email);
    }

    private void validateRegistrationInput(String name, String email, String password) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("Name is required");
        }
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        if (password == null || password.length() < 8) {
            throw new IllegalArgumentException("Password must be at least 8 characters");
        }
    }

    public record RegistrationResponse(Long id,
                                       String name,
                                       String email,
                                       String totpSecret,
                                       String otpAuthUrl,
                                       String qrCodeDataUrl) {
    }
}
