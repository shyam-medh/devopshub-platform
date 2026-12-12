package com.devopshub.catalog.dto;

import java.util.List;

public record ImportResponse(ComponentResponse component, List<String> unresolvedDependencies) {
}
