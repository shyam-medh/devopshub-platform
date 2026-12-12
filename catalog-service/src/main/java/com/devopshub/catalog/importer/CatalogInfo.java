package com.devopshub.catalog.importer;

import com.devopshub.catalog.entity.ComponentKind;
import com.devopshub.catalog.entity.Lifecycle;

import java.util.List;

/** Parsed content of a catalog-info.yaml. */
public record CatalogInfo(String name, String description, ComponentKind kind, Lifecycle lifecycle,
                          List<String> tags, List<String> techStack, List<String> dependsOn) {
}
