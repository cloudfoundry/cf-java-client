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

import java.time.Duration;
import java.util.Optional;
import java.util.function.Predicate;
import reactor.core.publisher.Mono;

/**
 * Utilities to cache the result of a {@link Mono}. Unlike {@link Mono#cache()}, an empty result is
 * not cached, and an error is only cached if asked for. This way a short failure, like an
 * unreachable server, does not break a client until it is restarted.
 */
public final class CachingUtils {

    private static final Duration INDEFINITELY = Duration.ofMillis(Long.MAX_VALUE);

    private CachingUtils() {}

    /**
     * Caches a successful result. Errors and empty results are not cached.
     *
     * @param source        the {@link Mono} to cache
     * @param cacheDuration how long to cache the result, or indefinitely if not present
     * @param <T>           the type of the result
     * @return the caching {@link Mono}
     */
    public static <T> Mono<T> cacheSuccessful(Mono<T> source, Optional<Duration> cacheDuration) {
        return cache(source, cacheDuration, error -> false);
    }

    /**
     * Caches a successful result, and the errors that match the given predicate. Other errors and
     * empty results are not cached.
     *
     * @param source        the {@link Mono} to cache
     * @param cacheDuration how long to cache the result, or indefinitely if not present
     * @param cacheError    whether to cache the given error, because retrying cannot help
     * @param <T>           the type of the result
     * @return the caching {@link Mono}
     */
    public static <T> Mono<T> cache(
            Mono<T> source, Optional<Duration> cacheDuration, Predicate<Throwable> cacheError) {
        Duration ttl = cacheDuration.orElse(INDEFINITELY);

        return source.cache(
                value -> ttl,
                error -> cacheError.test(error) ? ttl : Duration.ZERO,
                () -> Duration.ZERO);
    }
}
