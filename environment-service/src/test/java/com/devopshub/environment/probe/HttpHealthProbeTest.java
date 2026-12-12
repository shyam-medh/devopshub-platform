package com.devopshub.environment.probe;

import com.devopshub.environment.config.HealthProperties;
import com.devopshub.environment.entity.EnvironmentStatus;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;

import static org.assertj.core.api.Assertions.assertThat;

class HttpHealthProbeTest {

    private static HttpServer server;
    private static String base;
    private final HttpHealthProbe probe = new HttpHealthProbe(new HealthProperties(true, 60_000, 800, 150, 2, 30));

    @BeforeAll
    static void start() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/ok", ex -> {
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.createContext("/slow", ex -> {
            try {
                Thread.sleep(300);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            ex.sendResponseHeaders(200, -1);
            ex.close();
        });
        server.createContext("/fail", ex -> {
            ex.sendResponseHeaders(503, -1);
            ex.close();
        });
        server.createContext("/redirect", ex -> {
            ex.getResponseHeaders().add("Location", "http://169.254.169.254/");
            ex.sendResponseHeaders(302, -1);
            ex.close();
        });
        server.start();
        base = "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @AfterAll
    static void stop() {
        server.stop(0);
    }

    @Test
    void healthyWhenFast2xx() {
        ProbeResult r = probe.probe(base + "/", "/ok");
        assertThat(r.status()).isEqualTo(EnvironmentStatus.HEALTHY);
        assertThat(r.httpStatus()).isEqualTo(200);
    }

    @Test
    void degradedWhenSlow() {
        assertThat(probe.probe(base, "/slow").status()).isEqualTo(EnvironmentStatus.DEGRADED);
    }

    @Test
    void downOnErrorStatusRedirectsAndUnreachable() {
        assertThat(probe.probe(base, "/fail").status()).isEqualTo(EnvironmentStatus.DOWN);
        assertThat(probe.probe(base, "/redirect").status()).isEqualTo(EnvironmentStatus.DOWN);
        ProbeResult unreachable = probe.probe("http://127.0.0.1:1", "/ok");
        assertThat(unreachable.status()).isEqualTo(EnvironmentStatus.DOWN);
        assertThat(unreachable.httpStatus()).isNull();
    }
}
