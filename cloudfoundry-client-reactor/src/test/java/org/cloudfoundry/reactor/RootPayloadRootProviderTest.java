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

package org.cloudfoundry.reactor;

import static io.netty.handler.codec.http.HttpMethod.GET;
import static io.netty.handler.codec.http.HttpResponseStatus.INTERNAL_SERVER_ERROR;
import static io.netty.handler.codec.http.HttpResponseStatus.OK;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

final class RootPayloadRootProviderTest extends AbstractRestTest {

    private final RootPayloadRootProvider rootProvider =
            RootPayloadRootProvider.builder()
                    .apiHost("localhost")
                    .port(this.mockWebServer.getPort())
                    .secure(false)
                    .objectMapper(CONNECTION_CONTEXT.getObjectMapper())
                    .build();

    @Test
    void getRoot() {
        this.rootProvider
                .getRoot(CONNECTION_CONTEXT)
                .as(StepVerifier::create)
                .expectNext(String.format("http://localhost:%d", this.mockWebServer.getPort()))
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void getRootKey() {
        mockRequest(
                InteractionContext.builder()
                        .request(TestRequest.builder().method(GET).path("/").build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload("fixtures/GET_response.json")
                                        .build())
                        .build());

        this.rootProvider
                .getRoot("cloud_controller_v2", CONNECTION_CONTEXT)
                .as(StepVerifier::create)
                .expectNext(
                        String.format(
                                "http://api.run.pivotal.io:%d/v2", this.mockWebServer.getPort()))
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void getRootKeyAfterFailedRequest() {
        mockRequest(
                InteractionContext.builder()
                        .request(TestRequest.builder().method(GET).path("/").build())
                        .response(TestResponse.builder().status(INTERNAL_SERVER_ERROR).build())
                        .build());
        mockRequest(
                InteractionContext.builder()
                        .request(TestRequest.builder().method(GET).path("/").build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload("fixtures/GET_response.json")
                                        .build())
                        .build());

        // the token provider keeps the returned Mono, so the same Mono has to recover
        Mono<String> root = this.rootProvider.getRoot("cloud_controller_v2", CONNECTION_CONTEXT);

        root.as(StepVerifier::create).expectError().verify(Duration.ofSeconds(5));

        root.as(StepVerifier::create)
                .expectNext(
                        String.format(
                                "http://api.run.pivotal.io:%d/v2", this.mockWebServer.getPort()))
                .expectComplete()
                .verify(Duration.ofSeconds(5));
    }

    @Test
    void getRootKeyNoKey() {
        mockRequest(
                InteractionContext.builder()
                        .request(TestRequest.builder().method(GET).path("/").build())
                        .response(
                                TestResponse.builder()
                                        .status(OK)
                                        .payload("fixtures/GET_response.json")
                                        .build())
                        .build());

        this.rootProvider
                .getRoot("invalid-key", CONNECTION_CONTEXT)
                .as(StepVerifier::create)
                .expectError(IllegalArgumentException.class)
                .verify(Duration.ofSeconds(5));
    }
}
