package com.devopshub.auth.dto;

import java.util.List;

public record MeResponse(UserResponse user, List<MembershipResponse> teams) {
}
