package com.devopshub.deployment.client;

import java.util.Optional;

/** The peer-service lookups a deployment needs. Implemented over HTTP; stubbed in tests. */
public interface PeerServices {

    Optional<ComponentRef> findComponent(Long componentId);

    Optional<EnvironmentRef> findEnvironment(Long environmentId);
}
