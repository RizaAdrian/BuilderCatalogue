package org.work.buildercatalogue.adapter.out.catalogue;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpResponse;
import org.springframework.mock.http.client.MockClientHttpRequest;
import org.springframework.mock.http.client.MockClientHttpResponse;
import org.springframework.web.client.HttpServerErrorException;
import org.springframework.web.client.RestClient;
import org.work.buildercatalogue.domain.exception.InvalidCatalogueDataException;
import org.work.buildercatalogue.domain.model.BrickSet;
import org.work.buildercatalogue.domain.model.User;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.BooleanSupplier;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * How the adapter's cache behaves when several threads load catalogue data at the same time.
 *
 * <p>The HTTP layer is a fake request factory, so a test can hold a detail fetch open until it
 * decides to answer. That is what lets these tests see whether fetches overlap and what a second
 * caller does while the first one is still fetching.
 */
@Timeout(30)
class CatalogueApiAdapterConcurrencyTest {

    /** How long a held fetch, or a test waiting for a thread to block, waits before giving up. */
    private static final Duration PATIENCE = Duration.ofSeconds(5);
    private static final String USERS = "/api/users";
    private static final String SETS = "/api/sets";
    private static final String USER_BY_ID = "/api/user/by-id/";
    private static final String USER_BY_USERNAME = "/api/user/by-username/";
    private static final String SET_BY_NAME = "/api/set/by-name/";
    private static final String SET_BY_ID = "/api/set/by-id/";

    private final Map<String, AtomicInteger> requestCounts = new ConcurrentHashMap<>();

    /**
     * Answers a detail request for one user id. The argument is the 1-based number of this
     * request for that id, so a test can make the first attempt fail and the next succeed.
     */
    private volatile DetailAnswer detailAnswer = (id, attempt) -> userDetail(id);

    /** Whether set detail requests answer 500 instead of the one set, {@code set-0}. */
    private final AtomicBoolean setDetailFails = new AtomicBoolean();

    /**
     * More detail fetches than there are carrier threads must be able to be in flight at once.
     * With the HTTP call inside {@code ConcurrentHashMap.computeIfAbsent}, every carrier is pinned
     * by a blocked virtual thread, the remaining fetches can't start, and the held fetches time out.
     * This failure depends on the JDK: from Java 24 (JEP 491) a monitor no longer pins, so there the
     * old code would pass. The project targets Java 21.
     */
    @Test
    void detailFetchesOverlapBeyondTheNumberOfCarrierThreads() {
        int count = Math.max(4, Runtime.getRuntime().availableProcessors() + 2);
        CountDownLatch allInFlight = new CountDownLatch(count);
        AtomicBoolean allMet = new AtomicBoolean(true);
        detailAnswer = (id, attempt) -> {
            allInFlight.countDown();
            if (!awaitQuietly(allInFlight)) {
                allMet.set(false);
            }
            return userDetail(id);
        };

        List<User> users = adapter(count).findAllUsers();

        assertThat(allMet).as("all %d detail fetches were in flight at the same time", count).isTrue();
        assertThat(users).extracting(User::id).containsExactlyElementsOf(ids(count));
        assertThat(detailRequests()).isEqualTo(count);
    }

    @Test
    void concurrentCallersForOneIdShareOneFetch() throws Exception {
        HeldFetch held = holdFetches();
        CatalogueApiAdapter adapter = adapter(1);

        Caller first = Caller.start(() -> adapter.findByUsername("user-0"));
        held.awaitStarted();
        Caller second = Caller.start(() -> adapter.findByUsername("user-0"));
        second.awaitBlocked(() -> requests(USER_BY_USERNAME + "user-0") == 2);
        held.release();

        assertThat(first.result()).map(User::id).hasValue("id-0");
        assertThat(second.result()).map(User::id).hasValue("id-0");
        assertThat(detailRequests()).isEqualTo(1);
    }

    /**
     * A caller waiting for another caller's fetch can be interrupted. It gets an
     * {@link IllegalStateException}, keeps its interrupt flag, and the shared fetch is not
     * cancelled: the caller that started it still gets the user.
     */
    @Test
    void interruptedWaiterFailsButTheSharedFetchCompletes() throws Exception {
        HeldFetch held = holdFetches();
        CatalogueApiAdapter adapter = adapter(1);

        Caller first = Caller.start(() -> adapter.findByUsername("user-0"));
        held.awaitStarted();
        Caller second = Caller.start(() -> adapter.findByUsername("user-0"));
        second.awaitBlocked(() -> requests(USER_BY_USERNAME + "user-0") == 2);
        second.thread.interrupt();

        assertThat(second.failure()).isInstanceOf(IllegalStateException.class);
        assertThat(second.interruptedAfterwards).isTrue();
        held.release();
        assertThat(first.result()).map(User::id).hasValue("id-0");
        assertThat(detailRequests()).isEqualTo(1);
    }

    /** A waiter gets the original exception, not a CompletionException or ExecutionException. */
    @Test
    void waiterOfAFailedFetchGetsTheOriginalException() throws Exception {
        HeldFetch held = holdFetches((id, attempt) -> serverError());
        CatalogueApiAdapter adapter = adapter(1);

        Caller first = Caller.start(() -> adapter.findByUsername("user-0"));
        held.awaitStarted();
        Caller second = Caller.start(() -> adapter.findByUsername("user-0"));
        second.awaitBlocked(() -> requests(USER_BY_USERNAME + "user-0") == 2);
        held.release();

        assertThat(first.failure()).isInstanceOf(HttpServerErrorException.class);
        assertThat(second.failure()).isInstanceOf(HttpServerErrorException.class);
        assertThat(detailRequests()).isEqualTo(1);
    }

    @Test
    void failedFetchIsNotCachedSoTheNextCallRetries() {
        detailAnswer = (id, attempt) -> attempt == 1 ? serverError() : userDetail(id);
        CatalogueApiAdapter adapter = adapter(1);

        Caller.Outcome failed = Caller.run(() -> adapter.findByUsername("user-0"));
        Optional<User> retried = adapter.findByUsername("user-0");
        Optional<User> cached = adapter.findByUsername("user-0");

        assertThat(failed.failure()).isInstanceOf(HttpServerErrorException.class);
        assertThat(retried).map(User::id).hasValue("id-0");
        assertThat(cached).map(User::id).hasValue("id-0");
        assertThat(detailRequests()).isEqualTo(2);
    }

    @Test
    void unmappableDetailIsNotCachedSoTheNextCallRetries() {
        detailAnswer = (id, attempt) -> attempt == 1 ? json("""
                {"id":"%s","username":"user-0","collection":[
                  {"pieceId":"3005","variants":[{"color":"red","count":1}]}]}""".formatted(id))
                : userDetail(id);
        CatalogueApiAdapter adapter = adapter(1);

        Caller.Outcome failed = Caller.run(() -> adapter.findByUsername("user-0"));
        Optional<User> retried = adapter.findByUsername("user-0");

        assertThat(failed.failure()).isInstanceOf(InvalidCatalogueDataException.class);
        assertThat(retried).map(User::id).hasValue("id-0");
        assertThat(detailRequests()).isEqualTo(2);
    }

    /**
     * An {@link Error} from a fetch must still complete the shared future and leave the cache, or
     * every later caller for that id would wait forever. The waiter gets it wrapped in an
     * {@link IllegalStateException}; the next call retries.
     */
    @Test
    void errorFromAFetchReachesTheWaiterAndIsNotCached() throws Exception {
        HeldFetch held = holdFetches((id, attempt) -> {
            if (attempt == 1) {
                throw new LinkageError("broken fetch");
            }
            return userDetail(id);
        });
        CatalogueApiAdapter adapter = adapter(1);

        Caller first = Caller.start(() -> adapter.findByUsername("user-0"));
        held.awaitStarted();
        Caller second = Caller.start(() -> adapter.findByUsername("user-0"));
        second.awaitBlocked(() -> requests(USER_BY_USERNAME + "user-0") == 2);
        held.release();

        assertThat(first.failure()).isInstanceOf(LinkageError.class);
        assertThat(second.failure()).isInstanceOf(IllegalStateException.class).hasCauseInstanceOf(LinkageError.class);
        Caller third = Caller.start(() -> adapter.findByUsername("user-0"));
        assertThat(third.result()).map(User::id).hasValue("id-0");
        assertThat(detailRequests()).isEqualTo(2);
    }

    /** The set cache shares {@code getOrFetchOnce}; a failed set fetch is retried and then cached. */
    @Test
    void failedSetFetchIsNotCachedSoTheNextCallRetries() {
        setDetailFails.set(true);
        CatalogueApiAdapter adapter = adapter(1);

        assertThatThrownBy(() -> adapter.findByName("set-0")).isInstanceOf(HttpServerErrorException.class);
        setDetailFails.set(false);
        List<String> retried = adapter.findAllSets().stream().map(BrickSet::id).toList();
        List<String> cached = adapter.findAllSets().stream().map(BrickSet::id).toList();

        assertThat(retried).containsExactly("set-id-0");
        assertThat(cached).containsExactly("set-id-0");
        assertThat(requests(SET_BY_ID + "set-id-0")).isEqualTo(2);
    }

    /**
     * Builds an adapter over the fake HTTP layer, with {@code userCount} users named
     * {@code user-i} whose ids are {@code id-i}.
     *
     * @param userCount how many users the list endpoint returns
     * @return a new adapter with an empty cache
     */
    private CatalogueApiAdapter adapter(int userCount) {
        RestClient restClient = RestClient.builder()
                .baseUrl("https://catalogue.test")
                .requestFactory((uri, method) -> new FakeRequest(method, uri, userCount))
                .build();
        return CatalogueApiAdapter.create(restClient);
    }

    /**
     * Makes every detail fetch wait until the test releases it, then answer as before.
     *
     * @return the handle to observe and release the held fetches
     */
    private HeldFetch holdFetches() {
        return holdFetches(detailAnswer);
    }

    /**
     * Makes every detail fetch wait until the test releases it, then answer with {@code answer}.
     *
     * @param answer what a held fetch answers once released
     * @return the handle to observe and release the held fetches
     */
    private HeldFetch holdFetches(DetailAnswer answer) {
        HeldFetch held = new HeldFetch();
        detailAnswer = held.then(answer);
        return held;
    }

    private int requests(String path) {
        AtomicInteger count = requestCounts.get(path);
        return count == null ? 0 : count.get();
    }

    private int detailRequests() {
        return requestCounts.entrySet().stream()
                .filter(e -> e.getKey().startsWith(USER_BY_ID))
                .mapToInt(e -> e.getValue().get())
                .sum();
    }

    private static List<String> ids(int count) {
        return IntStream.range(0, count).mapToObj(i -> "id-" + i).toList();
    }

    private static boolean awaitQuietly(CountDownLatch latch) {
        try {
            return latch.await(PATIENCE.toMillis(), TimeUnit.MILLISECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private static ClientHttpResponse userDetail(String id) {
        String name = "user-" + id.substring("id-".length());
        return json("""
                {"id":"%s","username":"%s","collection":[
                  {"pieceId":"3005","variants":[{"color":"5","count":2}]}]}""".formatted(id, name));
    }

    private static ClientHttpResponse json(String body) {
        MockClientHttpResponse response =
                new MockClientHttpResponse(body.getBytes(StandardCharsets.UTF_8), HttpStatus.OK);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);
        return response;
    }

    private static ClientHttpResponse serverError() {
        return new MockClientHttpResponse("upstream failure".getBytes(StandardCharsets.UTF_8),
                HttpStatus.INTERNAL_SERVER_ERROR);
    }

    /** Produces the answer to one detail request. */
    @FunctionalInterface
    private interface DetailAnswer {
        /**
         * Answers one detail request.
         *
         * @param id      the user id asked for
         * @param attempt the 1-based number of this request for that id
         * @return the response to send
         */
        ClientHttpResponse answer(String id, int attempt);
    }

    /** A fake request that routes by path and counts every request it serves. */
    private final class FakeRequest extends MockClientHttpRequest {
        private final int userCount;

        /**
         * Creates the request.
         *
         * @param method    the HTTP method
         * @param uri       the full request URI
         * @param userCount how many users the list endpoint returns
         */
        private FakeRequest(HttpMethod method, URI uri, int userCount) {
            super(method, uri);
            this.userCount = userCount;
        }

        @Override
        protected ClientHttpResponse executeInternal() {
            String path = getURI().getPath();
            int attempt = requestCounts.computeIfAbsent(path, key -> new AtomicInteger()).incrementAndGet();
            if (path.equals(USERS)) {
                return json(users(userCount));
            }
            if (path.startsWith(USER_BY_USERNAME)) {
                String name = path.substring(USER_BY_USERNAME.length());
                return json(summary(name));
            }
            if (path.startsWith(USER_BY_ID)) {
                return detailAnswer.answer(path.substring(USER_BY_ID.length()), attempt);
            }
            if (path.equals(SETS) || path.startsWith(SET_BY_NAME)) {
                String summary =
                        "{\"id\":\"set-id-0\",\"name\":\"set-0\",\"setNumber\":\"1XX\",\"totalPieces\":2}";
                return json(path.equals(SETS) ? "{\"Sets\":[" + summary + "]}" : summary);
            }
            if (path.startsWith(SET_BY_ID)) {
                return setDetailFails.get() ? serverError() : json("""
                        {"id":"set-id-0","name":"set-0","setNumber":"1XX","pieces":[
                          {"part":{"designID":"3005","material":5,"partType":"rigid"},"quantity":2}]}""");
            }
            return new MockClientHttpResponse(new byte[0], HttpStatus.NOT_FOUND);
        }

        private static String users(int count) {
            List<String> entries = IntStream.range(0, count).mapToObj(i -> summary("user-" + i)).toList();
            return "{\"Users\":[" + String.join(",", entries) + "]}";
        }

        private static String summary(String name) {
            String id = "id-" + name.substring("user-".length());
            return "{\"id\":\"%s\",\"username\":\"%s\",\"location\":\"x\",\"brickCount\":2}".formatted(id, name);
        }
    }

    /** Holds detail fetches open until the test releases them. */
    private static final class HeldFetch {
        private final CountDownLatch started = new CountDownLatch(1);
        private final CountDownLatch released = new CountDownLatch(1);

        /**
         * Wraps an answer so it first signals that a fetch started, then waits for the release.
         *
         * @param answer what to answer once released
         * @return the holding answer
         */
        private DetailAnswer then(DetailAnswer answer) {
            return (id, attempt) -> {
                started.countDown();
                awaitQuietly(released);
                return answer.answer(id, attempt);
            };
        }

        private void awaitStarted() throws InterruptedException {
            assertThat(started.await(PATIENCE.toMillis(), TimeUnit.MILLISECONDS))
                    .as("a detail fetch started").isTrue();
        }

        private void release() {
            released.countDown();
        }
    }

    /** A platform thread calling the adapter, with its outcome. */
    private static final class Caller {
        private final Thread thread;
        private final AtomicReference<Outcome> outcome = new AtomicReference<>();
        private volatile boolean interruptedAfterwards;

        /** The result of one call: a value or the exception it threw. */
        private record Outcome(Optional<User> value, Throwable failure) {
        }

        /** A call to the adapter. */
        @FunctionalInterface
        private interface Call {
            /**
             * Calls the adapter.
             *
             * @return the user found
             */
            Optional<User> call();
        }

        private Caller(Call call) {
            this.thread = Thread.ofPlatform().unstarted(() -> {
                outcome.set(run(call));
                interruptedAfterwards = Thread.currentThread().isInterrupted();
            });
        }

        /**
         * Starts a call on a new platform thread.
         *
         * @param call the call
         * @return the running caller
         */
        private static Caller start(Call call) {
            Caller caller = new Caller(call);
            caller.thread.start();
            return caller;
        }

        /**
         * Runs a call on the current thread and captures its outcome.
         *
         * @param call the call
         * @return what it returned or threw
         */
        private static Outcome run(Call call) {
            try {
                return new Outcome(call.call(), null);
            } catch (RuntimeException | Error e) {
                return new Outcome(null, e);
            }
        }

        /**
         * Waits until the thread has passed a given point and is parked inside
         * {@code CatalogueApiAdapter.await}, i.e. waiting for the other caller's fetch. The thread
         * state alone is not enough: class loading or logging can park a thread earlier in its call.
         *
         * @param passed true once the thread has passed the point, e.g. made its username lookup
         * @throws InterruptedException if the test thread is interrupted
         */
        private void awaitBlocked(BooleanSupplier passed) throws InterruptedException {
            long deadline = System.nanoTime() + PATIENCE.toNanos();
            while (System.nanoTime() < deadline) {
                Thread.State state = thread.getState();
                if (passed.getAsBoolean() && (state == Thread.State.WAITING
                        || state == Thread.State.TIMED_WAITING) && isInAdapterAwait()) {
                    return;
                }
                Thread.sleep(5);
            }
            throw new AssertionError("the second caller never waited in CatalogueApiAdapter.await; state "
                    + thread.getState());
        }

        private boolean isInAdapterAwait() {
            return Arrays.stream(thread.getStackTrace()).anyMatch(frame ->
                    frame.getClassName().equals(CatalogueApiAdapter.class.getName())
                            && frame.getMethodName().equals("await"));
        }

        private Outcome finish() throws InterruptedException {
            assertThat(thread.join(PATIENCE.multipliedBy(2))).as("the caller finished").isTrue();
            return outcome.get();
        }

        private Optional<User> result() throws InterruptedException {
            Outcome finished = finish();
            assertThat(finished.failure()).as("the call failed").isNull();
            return finished.value();
        }

        private Throwable failure() throws InterruptedException {
            return finish().failure();
        }
    }
}
