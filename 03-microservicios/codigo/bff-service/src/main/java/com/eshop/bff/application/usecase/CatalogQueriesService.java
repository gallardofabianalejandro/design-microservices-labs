package com.eshop.bff.application.usecase;

import com.eshop.bff.domain.exception.InvalidQueryArgumentException;
import com.eshop.bff.domain.exception.UpstreamUnavailableException;
import com.eshop.bff.domain.model.Paged;
import com.eshop.bff.domain.model.Product;
import com.eshop.bff.domain.model.ProductResult;
import com.eshop.bff.domain.model.UserCredentials;
import com.eshop.bff.domain.port.in.CatalogQueries;
import com.eshop.bff.domain.port.out.CatalogClient;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.Semaphore;

/**
 * Los productos se piden por ids en una sola llamada por lote de 100 (cada id distinto una vez); si hay mas de un
 * lote, van en hilos virtuales con un semaforo que limita las llamadas simultaneas.
 */
public class CatalogQueriesService implements CatalogQueries {

    private static final int MAX_PAGE_SIZE = 100;

    private final CatalogClient catalog;
    private final int maxConcurrency;

    public CatalogQueriesService(CatalogClient catalog, int maxConcurrency) {
        if (maxConcurrency < 1) {
            throw new IllegalArgumentException("maxConcurrency debe ser al menos 1");
        }
        this.catalog = catalog;
        this.maxConcurrency = maxConcurrency;
    }

    @Override
    public Paged<Product> products(int page, int size, UserCredentials credentials) {
        if (page < 0 || size < 1 || size > MAX_PAGE_SIZE) {
            throw new InvalidQueryArgumentException("page debe ser >= 0 y size entre 1 y " + MAX_PAGE_SIZE);
        }
        return catalog.list(page, size, credentials);
    }

    @Override
    public Optional<Product> product(String id, UserCredentials credentials) {
        return catalog.find(parseId(id), credentials);
    }

    @Override
    public Map<Long, ProductResult> productsByIds(Collection<Long> ids, UserCredentials credentials) {
        var distinct = new ArrayList<>(new LinkedHashSet<>(ids));
        var permits = new Semaphore(maxConcurrency);
        var results = new LinkedHashMap<Long, ProductResult>();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var pending = new ArrayList<Future<Map<Long, ProductResult>>>();
            for (int from = 0; from < distinct.size(); from += CatalogClient.MAX_IDS) {
                var chunk = List.copyOf(distinct.subList(from, Math.min(from + CatalogClient.MAX_IDS, distinct.size())));
                pending.add(executor.submit(() -> resolve(chunk, credentials, permits)));
            }
            for (int i = 0; i < pending.size(); i++) {
                int from = i * CatalogClient.MAX_IDS;
                var chunk = distinct.subList(from, Math.min(from + CatalogClient.MAX_IDS, distinct.size()));
                results.putAll(await(pending.get(i), chunk));
            }
        }
        return results;
    }

    /** Una sola llamada por lote: lo que catalog no devuelve no existe; si cae, todo el lote queda no disponible. */
    private Map<Long, ProductResult> resolve(List<Long> chunk, UserCredentials credentials, Semaphore permits)
            throws InterruptedException {
        permits.acquire();
        try {
            var found = new LinkedHashMap<Long, Product>();
            catalog.findByIds(chunk, credentials).forEach(p -> found.put(p.id(), p));
            var byId = new LinkedHashMap<Long, ProductResult>();
            for (Long id : chunk) {
                var product = found.get(id);
                byId.put(id, product == null ? new ProductResult.Missing() : new ProductResult.Found(product));
            }
            return byId;
        } catch (UpstreamUnavailableException e) {
            return unavailable(chunk);
        } finally {
            permits.release();
        }
    }

    private static Map<Long, ProductResult> unavailable(List<Long> chunk) {
        var byId = new LinkedHashMap<Long, ProductResult>();
        chunk.forEach(id -> byId.put(id, new ProductResult.Unavailable()));
        return byId;
    }

    private static Map<Long, ProductResult> await(Future<Map<Long, ProductResult>> future, List<Long> chunk) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return unavailable(chunk);
        } catch (java.util.concurrent.ExecutionException e) {
            return unavailable(chunk);
        }
    }

    private static long parseId(String id) {
        try {
            return Long.parseLong(id);
        } catch (NumberFormatException e) {
            throw new InvalidQueryArgumentException("El id del producto debe ser numerico");
        }
    }
}
