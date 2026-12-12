package com.paypulse.api.web.dto;

import java.util.List;

public record LoginResponse(String token, long expiresInMinutes, List<String> roles) {}
