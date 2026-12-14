package com.eshop.gateway.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;

/** Upstream de prueba: un HttpServer del JDK en puerto libre que registra lo que recibe y responde un JSON fijo. */
public final class FakeUpstream implements AutoCloseable {

    /** Lo que llego al upstream: metodo, URI completa y headers (nombres en minuscula). */
    public record Received(String method, String uri, Map<String, String> headers, String body) { }

    private final String name;
    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private volatile int status = 200;
    private volatile long delayMillis;
    private final java.util.Map<String, String> responseHeaders = new java.util.concurrent.ConcurrentHashMap<>();

    public FakeUpstream(String name) {
        this.name = name;
        try {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir el upstream de prueba " + name, e);
        }
        server.createContext("/", exchange -> {
            var headers = new java.util.HashMap<String, String>();
            exchange.getRequestHeaders().forEach((k, v) -> headers.put(k.toLowerCase(java.util.Locale.ROOT), v.get(0)));
            var requestBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            received.add(new Received(exchange.getRequestMethod(), exchange.getRequestURI().toString(), headers, requestBody));
            if (delayMillis > 0) {
                try {
                    Thread.sleep(delayMillis);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    return;
                }
            }
            var body = ("{\"service\":\"" + name + "\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            responseHeaders.forEach((k, v) -> exchange.getResponseHeaders().add(k, v));
            exchange.sendResponseHeaders(status, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.setExecutor(java.util.concurrent.Executors.newCachedThreadPool());
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<Received> received() {
        return received;
    }

    public Received last() {
        return received.get(received.size() - 1);
    }

    public FakeUpstream respondingWith(int status) {
        this.status = status;
        return this;
    }

    public FakeUpstream withResponseHeader(String name, String value) {
        responseHeaders.put(name, value);
        return this;
    }

    public FakeUpstream delayingMillis(long delayMillis) {
        this.delayMillis = delayMillis;
        return this;
    }

    public void clear() {
        received.clear();
        status = 200;
        delayMillis = 0;
        responseHeaders.clear();
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
