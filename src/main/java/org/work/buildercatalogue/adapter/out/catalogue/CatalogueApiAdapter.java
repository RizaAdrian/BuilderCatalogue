package org.work.buildercatalogue.adapter.out.catalogue;

import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Function;

/**
 * Implements the outbound ports on top of the remote catalogue API.
 *
 * <p>List endpoints return only summaries, so every full user or set needs one extra call. Those
 * calls run in parallel on virtual threads, and the mapped results are cached by id for the
 * lifetime of the application. The cache never expires: fine for a read-mostly catalogue in a
 * coding exercise, but a real service would want a TTL (e.g. Caffeine) or explicit eviction.
 *
 * <p>The cache holds one {@link CompletableFuture} per id, and no HTTP call runs under a lock
 * (audit 25). The first caller for an id puts an empty future in the map, fetches on its own
 * thread, and completes the future. Callers that arrive meanwhile wait on that future, so each id
 * is fetched once. A failed fetch is removed from the map before it completes, so the next call
 * retries. Holding no lock matters on Java 21: a virtual thread blocked inside
 * {@code computeIfAbsent} pins its carrier thread, which capped parallelism at the CPU count.
 *
 * <p>Methods throw {@link org.springframework.web.client.RestClientException} when the API fails,
 * and {@link org.work.buildercatalogue.domain.exception.InvalidCatalogueDataException} when a
 * response can't be mapped.
 */
public class CatalogueApiAdapter implements LoadUserPort, LoadSetPort {

    private final CatalogueApiClient client;
    private final Map<String, CompletableFuture<User>> usersById = new ConcurrentHashMap<>();
    private final Map<String, CompletableFuture<BrickSet>> setsById = new ConcurrentHashMap<>();

    /**
     * Creates the adapter around an existing client; used directly by tests in this package.
     *
     * @param client the HTTP client for the catalogue API
     */
    CatalogueApiAdapter(CatalogueApiClient client) {
        this.client = client;
    }

    /**
     * Creates an adapter talking to the catalogue API through the given client.
     *
     * @param restClient a client whose base URL points at the catalogue API
     * @return a new adapter with an empty cache
     */
    public static CatalogueApiAdapter create(RestClient restClient) {
        return new CatalogueApiAdapter(new CatalogueApiClient(restClient));
    }

    @Override
    public Optional<User> findByUsername(String username) {
        return client.fetchUserByUsername(username).map(summary -> getUser(summary.id()));
    }

    @Override
    public List<User> findAllUsers() {
        List<String> ids = client.fetchUsers().stream().map(CatalogueApiDtos.UserSummary::id).toList();
        return fetchInParallel(ids, this::getUser);
    }

    @Override
    public Optional<BrickSet> findByName(String name) {
        return client.fetchSetByName(name).map(summary -> getSet(summary.id()));
    }

    @Override
    public List<BrickSet> findAllSets() {
        List<String> ids = client.fetchSets().stream().map(CatalogueApiDtos.SetSummary::id).toList();
        return fetchInParallel(ids, this::getSet);
    }

    private User getUser(String id) {
        return getOrFetchOnce(usersById, id, key -> CatalogueMapper.toUser(client.fetchUserById(key)));
    }

    private BrickSet getSet(String id) {
        return getOrFetchOnce(setsById, id, key -> CatalogueMapper.toBrickSet(client.fetchSetById(key)));
    }

    /**
     * Returns the cached value for an id, fetching it if no caller has yet. The fetch runs on the
     * calling thread with no lock held. Concurrent callers for the same id wait for that one fetch.
     *
     * @param cache the futures by id
     * @param id    the id to load
     * @param fetch fetches and maps the value for an id
     * @param <T>   the cached type
     * @return the value
     * @throws RuntimeException the fetch's own exception, unwrapped, also for waiting callers
     * @throws Error the fetch's own error, to the fetching caller only. Waiting callers get it
     *               wrapped in an {@link IllegalStateException}.
     * @throws IllegalStateException if the calling thread is interrupted while waiting
     */
    private static <T> T getOrFetchOnce(Map<String, CompletableFuture<T>> cache, String id, Function<String, T> fetch) {
        CompletableFuture<T> mine = new CompletableFuture<>();
        CompletableFuture<T> existing = cache.putIfAbsent(id, mine);
        if (existing != null) {
            return await(existing);
        }
        try {
            T value = fetch.apply(id);
            mine.complete(value);
            return value;
        } catch (Throwable failure) {
            // Remove first, so a caller arriving after the failure retries instead of reusing it.
            cache.remove(id, mine);
            mine.completeExceptionally(failure);
            throw failure;
        }
    }

    private static <T> List<T> fetchInParallel(List<String> ids, Function<String, T> fetch) {
        try (ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor()) {
            List<Future<T>> futures = ids.stream()
                    .map(id -> executor.submit(() -> fetch.apply(id)))
                    .toList();
            return futures.stream().map(CatalogueApiAdapter::await).toList();
        }
    }

    private static <T> T await(Future<T> future) {
        try {
            return future.get();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while loading catalogue data", e);
        } catch (ExecutionException e) {
            if (e.getCause() instanceof RuntimeException runtime) {
                throw runtime;
            }
            throw new IllegalStateException("Failed to load catalogue data", e.getCause());
        }
    }
}
