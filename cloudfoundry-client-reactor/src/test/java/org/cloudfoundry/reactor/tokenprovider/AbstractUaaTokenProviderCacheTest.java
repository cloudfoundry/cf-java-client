/*
 * Copyright 2026 the original author or authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.cloudfoundry.reactor.tokenprovider;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.cloudfoundry.reactor.ConnectionContext;
import org.cloudfoundry.uaa.UaaException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.scheduler.VirtualTimeScheduler;

final class AbstractUaaTokenProviderCacheTest {

    private final AtomicInteger requests = new AtomicInteger();

    private VirtualTimeScheduler scheduler;

    @BeforeEach
    void setUp() {
        this.scheduler = VirtualTimeScheduler.getOrSet();
    }

    @AfterEach
    void tearDown() {
        VirtualTimeScheduler.reset();
    }

    @Test
    void cacheToken() {
        Mono<String> cached =
                AbstractUaaTokenProvider.cacheResult(
                        connectionContext(Optional.empty()),
                        Mono.fromSupplier(() -> "test-token-" + this.requests.incrementAndGet()));

        assertThat(cached.block()).isEqualTo("test-token-1");
        this.scheduler.advanceTimeBy(Duration.ofDays(365));
        assertThat(cached.block()).isEqualTo("test-token-1");
    }

    @Test
    void cacheTokenForCacheDuration() {
        Mono<String> cached =
                AbstractUaaTokenProvider.cacheResult(
                        connectionContext(Optional.of(Duration.ofMinutes(5))),
                        Mono.fromSupplier(() -> "test-token-" + this.requests.incrementAndGet()));

        assertThat(cached.block()).isEqualTo("test-token-1");
        this.scheduler.advanceTimeBy(Duration.ofMinutes(6));
        assertThat(cached.block()).isEqualTo("test-token-2");
    }

    @Test
    void doNotCacheUnavailableServer() {
        assertFailedRequestIsNotCached(new IllegalStateException("UAA unavailable"));
    }

    @Test
    void doNotCacheServerError() {
        assertFailedRequestIsNotCached(
                new UaaException(503, "unavailable", "Service Unavailable", "{}"));
    }

    @Test
    void cacheRejectedCredentials() {
        for (int statusCode : new int[] {400, 401, 403}) {
            this.requests.set(0);
            Mono<String> cached =
                    AbstractUaaTokenProvider.cacheResult(
                            connectionContext(Optional.empty()),
                            failFirstRequest(
                                    new UaaException(
                                            statusCode, "invalid_grant", "Bad credentials", "{}")));

            assertThatThrownBy(cached::block).isInstanceOf(UaaException.class);
            assertThatThrownBy(cached::block).isInstanceOf(UaaException.class);
            assertThat(this.requests.get()).as("status code %d", statusCode).isEqualTo(1);
        }
    }

    @Test
    void retryRejectedCredentialsAfterCacheDuration() {
        Mono<String> cached =
                AbstractUaaTokenProvider.cacheResult(
                        connectionContext(Optional.of(Duration.ofMinutes(5))),
                        failFirstRequest(
                                new UaaException(401, "unauthorized", "Bad credentials", "{}")));

        assertThatThrownBy(cached::block).isInstanceOf(UaaException.class);
        this.scheduler.advanceTimeBy(Duration.ofMinutes(6));
        assertThat(cached.block()).isEqualTo("test-token");
    }

    private void assertFailedRequestIsNotCached(Throwable error) {
        Mono<String> cached =
                AbstractUaaTokenProvider.cacheResult(
                        connectionContext(Optional.empty()), failFirstRequest(error));

        assertThatThrownBy(cached::block).isSameAs(error);
        assertThat(cached.block()).isEqualTo("test-token");
        assertThat(cached.block()).isEqualTo("test-token");
        assertThat(this.requests.get()).isEqualTo(2);
    }

    private Mono<String> failFirstRequest(Throwable error) {
        return Mono.defer(
                () ->
                        this.requests.incrementAndGet() == 1
                                ? Mono.error(error)
                                : Mono.just("test-token"));
    }

    private static ConnectionContext connectionContext(Optional<Duration> cacheDuration) {
        ConnectionContext connectionContext = mock(ConnectionContext.class);
        when(connectionContext.getCacheDuration()).thenReturn(cacheDuration);
        return connectionContext;
    }
}
