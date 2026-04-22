package com.example.auction.security.dto;

import com.example.auction.user.domain.Role;

public record RegisterRequest(String username, String email, String password, Role role) {}
