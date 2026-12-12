package com.devopshub.environment.client;

import com.devopshub.common.client.ServiceClients;
import com.devopshub.common.error.DevOpsHubException;
import com.devopshub.environment.config.ServiceUrlsProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.Optional;

@Component
public class HttpCatalogClient implements CatalogClient {

    private static final Logger log = LoggerFactory.getLogger(HttpCatalogClient.class);

    private final RestClient client;

    public HttpCatalogClient(ServiceUrlsProperties urls) {
        this.client = ServiceClients.create(urls.catalogUrl());
    }

    @Override
    public Optional<ComponentRef> findComponent(Long componentId) {
        try {
            return Optional.ofNullable(client.get().uri("/api/components/{id}", componentId)
                    .retrieve().body(ComponentRef.class));
        } catch (HttpClientErrorException.NotFound ex) {
            return Optional.empty();
        } catch (HttpClientErrorException ex) {
            log.warn("catalog-service rejected component lookup {}: {}", componentId, ex.getStatusCode());
            throw DevOpsHubException.unavailable("catalog-service rejected the request (" + ex.getStatusCode().value() + ")");
        } catch (RestClientException ex) {
            log.error("catalog-service unreachable: {}", ex.getMessage());
            throw DevOpsHubException.unavailable("catalog-service is currently unavailable");
        }
    }
}
