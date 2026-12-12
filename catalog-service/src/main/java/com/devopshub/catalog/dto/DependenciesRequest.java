package com.devopshub.catalog.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.Set;

/** The complete new set of components this component depends on (replaces the previous set). */
public record DependenciesRequest(@NotNull @Size(max = 100) Set<Long> componentIds) {
}
