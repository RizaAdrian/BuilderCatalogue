package org.work.buildercatalogue.adapter.out.catalogue;

import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.application.port.out.LoadSetPort;
import org.work.buildercatalogue.application.port.out.LoadUserPort;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;

import java.util.List;
import java.util.Map;
import java.util.Optional;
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
 * <p>Known limitation (audit 07): the HTTP call for an uncached id runs inside
 * {@code ConcurrentHashMap.computeIfAbsent}, which holds a lock while it runs. Other ids in the
 * same bin wait. On Java 21 a virtual thread blocking under that lock also pins its carrier
 * thread, which can cap parallelism near the CPU count.
 *
 * <p>Methods throw {@link org.springframework.web.client.RestClientException} when the API fails,
 * and {@link IllegalStateException} when a response can't be mapped.
 */
public class CatalogueApiAdapter implements LoadUserPort, LoadSetPort {

    private final CatalogueApiClient client;
    private final Map<String, User> usersById = new ConcurrentHashMap<>();
    private final Map<String, BrickSet> setsById = new ConcurrentHashMap<>();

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
        return client.fetchUserByUsername(username).map(summary -> userById(summary.id()));
    }

    @Override
    public List<User> findAllUsers() {
        List<String> ids = client.fetchUsers().stream().map(CatalogueApiDtos.UserSummary::id).toList();
        return fetchInParallel(ids, this::userById);
    }

    @Override
    public Optional<BrickSet> findByName(String name) {
        return client.fetchSetByName(name).map(summary -> setById(summary.id()));
    }

    @Override
    public List<BrickSet> findAllSets() {
        List<String> ids = client.fetchSets().stream().map(CatalogueApiDtos.SetSummary::id).toList();
        return fetchInParallel(ids, this::setById);
    }

    private User userById(String id) {
        return usersById.computeIfAbsent(id, key -> CatalogueMapper.toUser(client.fetchUserById(key)));
    }

    private BrickSet setById(String id) {
        return setsById.computeIfAbsent(id, key -> CatalogueMapper.toBrickSet(client.fetchSetById(key)));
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
