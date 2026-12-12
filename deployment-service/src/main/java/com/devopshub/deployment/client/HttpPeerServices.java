package com.devopshub.deployment.client;

import com.devopshub.common.client.ServiceClients;
import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.deployment.config.ServiceUrlsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

/** Calls catalog-service and environment-service with the caller's token, short timeouts and clean 503s. */
@Component
public class HttpPeerServices implements PeerServices {

    private static final Logger log = LoggerFactory.getLogger(HttpPeerServices.class);

    private final RestClient catalog;
    private final RestClient environments;

    public HttpPeerServices(ServiceUrlsProperties urls) {
        this.catalog = ServiceClients.create(urls.catalogUrl());
        this.environments = ServiceClients.create(urls.environmentUrl());
    }

    @Override
    public Optional<ComponentRef> findComponent(Long componentId) {
        return fetch(catalog, "/api/components/{id}", componentId, ComponentRef.class, "catalog-service");
    }

    @Override
    public Optional<EnvironmentRef> findEnvironment(Long environmentId) {
        return fetch(environments, "/api/environments/{id}", environmentId, EnvironmentRef.class, "environment-service");
    }

    private <T> Optional<T> fetch(RestClient client, String path, Long id, Class<T> type, String service) {
        try {
            return Optional.ofNullable(client.get().uri(path, id).retrieve().body(type));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            log.warn("{} rejected lookup {}: {}", service, id, ex.getStatusCode());
            throw DevOpsHubException.unavailable(service + " rejected the request (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            log.error("{} unreachable: {}", service, ex.getMessage());
            throw DevOpsHubException.unavailable(service + " is currently unavailable");
        }
    }
}
