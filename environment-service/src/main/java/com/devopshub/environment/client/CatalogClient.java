package com.devopshub.environment.client;

import java.util.Optional;

public interface CatalogClient {

    /** Empty when the component does not exist. Throws a 503 DevOpsHubException when catalog-service is unreachable. */
    Optional<ComponentRef> findComponent(Long componentId);
}
