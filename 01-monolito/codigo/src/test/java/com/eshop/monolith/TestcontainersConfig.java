package com.eshop.monolith;

import static org.testcontainers.utility.DockerImageName.parse;

import org.springframework.boot.test.context.TestConfiguration;

/** Dependencias reales (Testcontainers) segun las capacidades del servicio; las comparten los tests y TestApplication. */
@TestConfiguration(proxyBeanMethods = false)
public class TestcontainersConfig {
}
