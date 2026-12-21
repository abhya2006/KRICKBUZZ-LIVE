package com.krickbuzz.live.auth;

import com.krickbuzz.live.entity.Role;

import java.util.UUID;

public record AuthPrincipal(UUID id, String email, String name, Role role) { }
