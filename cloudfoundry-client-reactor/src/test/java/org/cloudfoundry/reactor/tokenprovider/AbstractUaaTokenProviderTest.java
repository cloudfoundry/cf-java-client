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
import static org.mockito.Mockito.mock;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.cloudfoundry.reactor.ConnectionContext;
import org.junit.jupiter.api.Test;

final class AbstractUaaTokenProviderTest {

    @Test
    void emitRefreshTokensConcurrently() throws Exception {
        int threads = 16;
        int emissionsPerThread = 2_000;

        PasswordGrantTokenProvider tokenProvider =
                PasswordGrantTokenProvider.builder()
                        .username("test-username")
                        .password("test-password")
                        .build();
        ConnectionContext connectionContext = mock(ConnectionContext.class);

        ExecutorService executor = Executors.newFixedThreadPool(threads);
        try {
            CountDownLatch start = new CountDownLatch(1);
            List<Future<Void>> results = new ArrayList<>();
            for (int thread = 0; thread < threads; thread++) {
                int id = thread;
                Callable<Void> task =
                        () -> {
                            start.await();
                            for (int i = 0; i < emissionsPerThread; i++) {
                                tokenProvider.emitRefreshToken(
                                        connectionContext, "token-" + id + "-" + i);
                            }
                            return null;
                        };
                results.add(executor.submit(task));
            }
            start.countDown();

            for (Future<Void> result : results) {
                result.get(30, TimeUnit.SECONDS);
            }
        } finally {
            executor.shutdownNow();
        }

        assertThat(tokenProvider.getRefreshTokens(connectionContext).blockFirst())
                .startsWith("token-");
    }

    @Test
    void emitRefreshTokenWhileAnotherEmissionIsInProgress() throws Exception {
        PasswordGrantTokenProvider tokenProvider =
                PasswordGrantTokenProvider.builder()
                        .username("test-username")
                        .password("test-password")
                        .build();
        ConnectionContext connectionContext = mock(ConnectionContext.class);

        CountDownLatch firstEmissionStarted = new CountDownLatch(1);
        CountDownLatch releaseFirstEmission = new CountDownLatch(1);
        tokenProvider
                .getRefreshTokens(connectionContext)
                .subscribe(
                        token -> {
                            if ("first".equals(token)) {
                                firstEmissionStarted.countDown();
                                await(releaseFirstEmission);
                            }
                        });

        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<?> first =
                    executor.submit(
                            () -> tokenProvider.emitRefreshToken(connectionContext, "first"));
            assertThat(firstEmissionStarted.await(5, TimeUnit.SECONDS)).isTrue();

            Future<?> second =
                    executor.submit(
                            () -> tokenProvider.emitRefreshToken(connectionContext, "second"));
            Thread.sleep(200);
            assertThat(second.isDone()).isFalse();

            releaseFirstEmission.countDown();
            first.get(5, TimeUnit.SECONDS);
            second.get(5, TimeUnit.SECONDS);
        } finally {
            releaseFirstEmission.countDown();
            executor.shutdownNow();
        }

        assertThat(
                        tokenProvider
                                .getRefreshTokens(connectionContext)
                                .blockFirst(Duration.ofSeconds(5)))
                .isEqualTo("second");
    }

    private static void await(CountDownLatch latch) {
        try {
            latch.await(5, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
