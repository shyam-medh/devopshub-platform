package com.devopshub.environment.probe;

import com.devopshub.common.error.DevOpsHubException;

import java.net.InetAddress;
import java.net.URI;
import java.net.UnknownHostException;

/**
 * Basic SSRF protection for user-supplied environment URLs: http(s) only, no embedded credentials,
 * and never the link-local range used by cloud metadata services (169.254.0.0/16, fe80::/10).
 * Loopback and private ranges stay allowed because internal environments are the normal case.
 */
public final class UrlGuard {

    private UrlGuard() {
    }

    public static URI validate(String url) {
        URI uri;
        try {
            uri = URI.create(url.trim());
        } catch (IllegalArgumentException ex) {
            throw DevOpsHubException.badRequest("INVALID_URL", "serverUrl is not a valid URL");
        }
        String scheme = uri.getScheme();
        if (scheme == null || !(scheme.equalsIgnoreCase("http") || scheme.equalsIgnoreCase("https"))) {
            throw DevOpsHubException.badRequest("INVALID_URL", "serverUrl must use http or https");
        }
        if (uri.getHost() == null || uri.getUserInfo() != null) {
            throw DevOpsHubException.badRequest("INVALID_URL", "serverUrl must have a host and must not contain credentials");
        }
        try {
            for (InetAddress address : InetAddress.getAllByName(uri.getHost())) {
                if (address.isLinkLocalAddress() || address.isAnyLocalAddress() || address.isMulticastAddress()) {
                    throw DevOpsHubException.badRequest("URL_NOT_ALLOWED", "serverUrl points to a disallowed address range");
                }
            }
        } catch (UnknownHostException ignored) {
            // unresolved names are allowed (they will simply probe as DOWN)
        }
        return uri;
    }
}
