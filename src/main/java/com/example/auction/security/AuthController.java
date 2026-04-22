package com.example.auction.security;

import com.example.auction.exception.AuctionException;
import com.example.auction.security.dto.AuthResponse;
import com.example.auction.security.dto.LoginRequest;
import com.example.auction.security.dto.RegisterRequest;
import com.example.auction.user.UserRepository;
import com.example.auction.user.domain.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class AuthController {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final AuthenticationManager authenticationManager;
    private final UserDetailsServiceImpl userDetailsService;

    @PostMapping("/register")
    public ResponseEntity<AuthResponse> register(@RequestBody RegisterRequest request) {
        if (userRepository.existsByUsername(request.username())) {
            throw new AuctionException("Username already taken", HttpStatus.CONFLICT);
        }
        if (userRepository.existsByEmail(request.email())) {
            throw new AuctionException("Email already taken", HttpStatus.CONFLICT);
        }
        var user = User.builder()
                .username(request.username())
                .email(request.email())
                .password(passwordEncoder.encode(request.password()))
                .role(request.role())
                .createdAt(LocalDateTime.now())
                .build();
        userRepository.save(user);
        return ResponseEntity.status(HttpStatus.CREATED).body(new AuthResponse(
                jwtService.generateToken(user),
                jwtService.generateRefreshToken(user)
        ));
    }

    @PostMapping("/login")
    public ResponseEntity<AuthResponse> login(@RequestBody LoginRequest request) {
        Authentication auth = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(request.username(), request.password()));
        User user = (User) auth.getPrincipal();
        return ResponseEntity.ok(new AuthResponse(
                jwtService.generateToken(user),
                jwtService.generateRefreshToken(user)
        ));
    }

    @PostMapping("/refresh")
    public ResponseEntity<AuthResponse> refresh(@RequestHeader("Authorization") String authHeader) {
        String token = authHeader.substring(7);
        String username = jwtService.extractUsername(token);
        User user = (User) userDetailsService.loadUserByUsername(username);
        if (!jwtService.isTokenValid(token, user)) {
            throw new AuctionException("Invalid refresh token", HttpStatus.UNAUTHORIZED);
        }
        return ResponseEntity.ok(new AuthResponse(jwtService.generateToken(user), token));
    }
}
