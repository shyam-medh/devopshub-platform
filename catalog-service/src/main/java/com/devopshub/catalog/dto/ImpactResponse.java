package com.devopshub.catalog.dto;

import java.util.List;

/** "Blast radius": everything that directly or transitively depends on a component. */
public record ImpactResponse(Long componentId, List<ImpactedComponent> impacted) {

    public record ImpactedComponent(Long id, String name, String slug, int depth) {
    }
}
