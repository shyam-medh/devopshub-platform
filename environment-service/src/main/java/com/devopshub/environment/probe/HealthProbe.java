package com.devopshub.environment.probe;

public interface HealthProbe {

    ProbeResult probe(String serverUrl, String healthCheckPath);
}
