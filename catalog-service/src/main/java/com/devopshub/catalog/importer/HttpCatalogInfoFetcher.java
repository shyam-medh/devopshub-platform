package com.devopshub.catalog.importer;

import com.devopshub.common.error.DevOpsHubException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.URI;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;

/**
 * Fetches over HTTPS only, from allow-listed hosts only, without following redirects, with a size cap.
 */
@Component
public class HttpCatalogInfoFetcher implements CatalogInfoFetcher {

    private static final int MAX_BYTES = 64 * 1024;

    private final List<String> allowedHosts;
    private final RestClient restClient;

    public HttpCatalogInfoFetcher(@Value("${devopshub.catalog.import-allowed-hosts}") String[] allowedHosts) {
        this.allowedHosts = Arrays.stream(allowedHosts).map(String::trim).toList();
        HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5))
                .followRedirects(HttpClient.Redirect.NEVER).build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().requestFactory(factory).build();
    }

    @Override
    public String fetch(URI uri) {
        if (!"https".equalsIgnoreCase(uri.getScheme()) || uri.getHost() == null || !allowedHosts.contains(uri.getHost())) {
            throw DevOpsHubException.badRequest("IMPORT_HOST_NOT_ALLOWED", "Import is not allowed from this host");
        }
        try {
            byte[] body = restClient.get().uri(uri).retrieve().body(byte[].class);
            if (body == null || body.length == 0) {
                throw DevOpsHubException.badRequest("CATALOG_INFO_EMPTY", "catalog-info.yaml is empty");
            }
            if (body.length > MAX_BYTES) {
                throw DevOpsHubException.badRequest("CATALOG_INFO_TOO_LARGE", "catalog-info.yaml is larger than 64 KB");
            }
            return new String(body, java.nio.charset.StandardCharsets.UTF_8);
        } catch (RestClientException ex) {
            throw DevOpsHubException.badRequest("CATALOG_INFO_UNAVAILABLE",
                    "Could not download catalog-info.yaml from the repository");
        }
    }
}
