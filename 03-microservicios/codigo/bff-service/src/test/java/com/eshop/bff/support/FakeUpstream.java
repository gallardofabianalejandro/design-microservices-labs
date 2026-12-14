package com.eshop.bff.support;

import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;

/** Upstream de prueba: HttpServer del JDK en puerto libre que registra lo recibido y responde por ruta. */
public final class FakeUpstream implements AutoCloseable {

    /** Lo que llego: metodo, URI completa (con query), headers en minuscula. */
    public record Received(String method, String uri, Map<String, String> headers) {
        public String path() {
            int q = uri.indexOf('?');
            return q < 0 ? uri : uri.substring(0, q);
        }
    }

    public record Reply(int status, String body) { }

    private final HttpServer server;
    private final List<Received> received = new CopyOnWriteArrayList<>();
    private final Map<String, Reply> routes = new ConcurrentHashMap<>();
    private final AtomicInteger inFlight = new AtomicInteger();
    private final AtomicInteger maxInFlight = new AtomicInteger();
    private volatile Function<Received, Reply> fallback = r -> new Reply(404, "{}");
    private volatile long delayMillis;

    public FakeUpstream() {
        try {
            this.server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        } catch (IOException e) {
            throw new IllegalStateException("No se pudo abrir el upstream de prueba", e);
        }
        server.createContext("/", exchange -> {
            var headers = new HashMap<String, String>();
            exchange.getRequestHeaders().forEach((k, v) -> headers.put(k.toLowerCase(Locale.ROOT), v.get(0)));
            var request = new Received(exchange.getRequestMethod(), exchange.getRequestURI().toString(), headers);
            received.add(request);
            int now = inFlight.incrementAndGet();
            maxInFlight.accumulateAndGet(now, Math::max);
            try {
                if (delayMillis > 0) {
                    Thread.sleep(delayMillis);
                }
                var reply = routes.getOrDefault(request.path(), fallback.apply(request));
                var body = reply.body().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().add("Content-Type", "application/json");
                exchange.sendResponseHeaders(reply.status(), body.length);
                exchange.getResponseBody().write(body);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            } catch (IOException e) {
                // el cliente corto por timeout: nada que responder
            } finally {
                inFlight.decrementAndGet();
                exchange.close();
            }
        });
        server.setExecutor(Executors.newCachedThreadPool());
        server.start();
    }

    public String url() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    public List<Received> received() {
        return received;
    }

    public int maxInFlight() {
        return maxInFlight.get();
    }

    public FakeUpstream route(String path, int status, String body) {
        routes.put(path, new Reply(status, body));
        return this;
    }

    public FakeUpstream fallback(Function<Received, Reply> fallback) {
        this.fallback = fallback;
        return this;
    }

    public FakeUpstream delayingMillis(long delayMillis) {
        this.delayMillis = delayMillis;
        return this;
    }

    public void clear() {
        received.clear();
        routes.clear();
        fallback = r -> new Reply(404, "{}");
        delayMillis = 0;
        inFlight.set(0);
        maxInFlight.set(0);
    }

    @Override
    public void close() {
        server.stop(0);
    }
}
