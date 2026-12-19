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
package org.cloudfoundry.reactor.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.scheduler.VirtualTimeScheduler;

final class CachingUtilsTest {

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
    void cacheSuccessfulResultIndefinitely() {
        Mono<String> cached = CachingUtils.cacheSuccessful(succeedWithCounter(), Optional.empty());

        assertThat(cached.block()).isEqualTo("result-1");
        this.scheduler.advanceTimeBy(Duration.ofDays(365 * 10));
        assertThat(cached.block()).isEqualTo("result-1");
        assertThat(this.requests.get()).isEqualTo(1);
    }

    @Test
    void cacheSuccessfulResultForCacheDuration() {
        Mono<String> cached =
                CachingUtils.cacheSuccessful(
                        succeedWithCounter(), Optional.of(Duration.ofMinutes(5)));

        assertThat(cached.block()).isEqualTo("result-1");
        this.scheduler.advanceTimeBy(Duration.ofMinutes(4));
        assertThat(cached.block()).isEqualTo("result-1");
        this.scheduler.advanceTimeBy(Duration.ofMinutes(2));
        assertThat(cached.block()).isEqualTo("result-2");
    }

    @Test
    void doNotCacheError() {
        Mono<String> cached = CachingUtils.cacheSuccessful(failFirstRequest(), Optional.empty());

        assertThatThrownBy(cached::block).isInstanceOf(IllegalStateException.class);
        assertThat(cached.block()).isEqualTo("result-2");
        assertThat(cached.block()).isEqualTo("result-2");
        assertThat(this.requests.get()).isEqualTo(2);
    }

    @Test
    void doNotCacheEmptyResult() {
        Mono<String> source =
                Mono.defer(
                        () ->
                                this.requests.incrementAndGet() == 1
                                        ? Mono.empty()
                                        : Mono.just("result"));
        Mono<String> cached = CachingUtils.cacheSuccessful(source, Optional.empty());

        assertThat(cached.block()).isNull();
        assertThat(cached.block()).isEqualTo("result");
        assertThat(this.requests.get()).isEqualTo(2);
    }

    @Test
    void cacheMatchingErrorForCacheDuration() {
        Mono<String> cached =
                CachingUtils.cache(
                        failFirstRequest(),
                        Optional.of(Duration.ofMinutes(5)),
                        error -> error instanceof IllegalStateException);

        assertThatThrownBy(cached::block).isInstanceOf(IllegalStateException.class);
        this.scheduler.advanceTimeBy(Duration.ofMinutes(4));
        assertThatThrownBy(cached::block).isInstanceOf(IllegalStateException.class);
        assertThat(this.requests.get()).isEqualTo(1);

        this.scheduler.advanceTimeBy(Duration.ofMinutes(2));
        assertThat(cached.block()).isEqualTo("result-2");
    }

    @Test
    void doNotCacheOtherError() {
        Mono<String> cached =
                CachingUtils.cache(
                        failFirstRequest(),
                        Optional.empty(),
                        error -> error instanceof IllegalArgumentException);

        assertThatThrownBy(cached::block).isInstanceOf(IllegalStateException.class);
        assertThat(cached.block()).isEqualTo("result-2");
    }

    private Mono<String> succeedWithCounter() {
        return Mono.fromSupplier(() -> "result-" + this.requests.incrementAndGet());
    }

    private Mono<String> failFirstRequest() {
        return Mono.defer(
                () ->
                        this.requests.incrementAndGet() == 1
                                ? Mono.error(new IllegalStateException("server unavailable"))
                                : Mono.just("result-" + this.requests.get()));
    }
}
