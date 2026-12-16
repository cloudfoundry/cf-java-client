/*
 * Copyright 2013-2021 the original author or authors.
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

package org.cloudfoundry.reactor.uaa;

import static io.netty.handler.codec.http.HttpMethod.GET;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;

import java.time.Duration;
import java.time.Instant;
import java.util.Date;
import org.cloudfoundry.reactor.InteractionContext;
import org.cloudfoundry.reactor.TestRequest;
import org.cloudfoundry.reactor.TestResponse;
import org.cloudfoundry.uaa.UaaClient;
import org.cloudfoundry.uaa.ratelimit.Current;
import org.cloudfoundry.uaa.ratelimit.RatelimitRequest;
import org.cloudfoundry.uaa.ratelimit.RatelimitResponse;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

final class ReactorRatelimitTest extends AbstractUaaApiTest {

    @Test
    void disabled() {
        mockRequest(
                InteractionContext.builder()
                        .request(
                                TestRequest.builder()
                                        .method(GET)
                                        .path("/RateLimitingStatus")
                                        .build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload(
                                                "fixtures/uaa/ratelimit/GET_response_disabled.json")
                                        .build())
                        .build());

        UaaClient client =
                ReactorUaaClient.builder()
                        .connectionContext(CONNECTION_CONTEXT)
                        .root(this.root)
                        .tokenProvider(TOKEN_PROVIDER)
                        .build();
        client.rateLimit()
                .getRatelimit(RatelimitRequest.builder().build())
                .as(StepVerifier::create)
                .expectNext(
                        RatelimitResponse.builder()
                                .currentData(
                                        Current.builder()
                                                .status("DISABLED")
                                                .timeOfCurrent(
                                                        Date.from(
                                                                Instant.parse(
                                                                        "1970-01-13T11:09:17Z")))
                                                .build())
                                .build())
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void pending() {
        mockRequest(
                InteractionContext.builder()
                        .request(
                                TestRequest.builder()
                                        .method(GET)
                                        .path("/RateLimitingStatus")
                                        .build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload("fixtures/uaa/ratelimit/GET_response_pending.json")
                                        .build())
                        .build());

        UaaClient client =
                ReactorUaaClient.builder()
                        .connectionContext(CONNECTION_CONTEXT)
                        .root(this.root)
                        .tokenProvider(TOKEN_PROVIDER)
                        .build();
        client.rateLimit()
                .getRatelimit(RatelimitRequest.builder().build())
                .as(StepVerifier::create)
                .expectNext(
                        RatelimitResponse.builder()
                                .currentData(
                                        Current.builder()
                                                .status("PENDING")
                                                .timeOfCurrent(
                                                        Date.from(
                                                                Instant.parse(
                                                                        "1970-01-13T11:09:17Z")))
                                                .error("Some error description")
                                                .build())
                                .build())
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void active() {
        mockRequest(
                InteractionContext.builder()
                        .request(
                                TestRequest.builder()
                                        .method(GET)
                                        .path("/RateLimitingStatus")
                                        .build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload("fixtures/uaa/ratelimit/GET_response_active.json")
                                        .build())
                        .build());

        UaaClient client =
                ReactorUaaClient.builder()
                        .connectionContext(CONNECTION_CONTEXT)
                        .root(this.root)
                        .tokenProvider(TOKEN_PROVIDER)
                        .build();
        client.rateLimit()
                .getRatelimit(RatelimitRequest.builder().build())
                .as(StepVerifier::create)
                .expectNext(
                        RatelimitResponse.builder()
                                .currentData(
                                        Current.builder()
                                                .status("ACTIVE")
                                                .timeOfCurrent(
                                                        Date.from(
                                                                Instant.parse(
                                                                        "1970-01-13T11:09:17Z")))
                                                .limiterMappings(5)
                                                .build())
                                .build())
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }
}
