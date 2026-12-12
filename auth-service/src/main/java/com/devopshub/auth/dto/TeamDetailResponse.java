package com.devopshub.auth.dto;

import java.util.List;

public record TeamDetailResponse(TeamResponse team, List<MemberResponse> members) {
}
