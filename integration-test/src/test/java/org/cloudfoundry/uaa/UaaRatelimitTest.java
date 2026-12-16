package org.cloudfoundry.uaa;

import java.time.Duration;
import org.cloudfoundry.ThrottlingUaaClient;
import org.cloudfoundry.uaa.ratelimit.Current;
import org.cloudfoundry.uaa.ratelimit.RatelimitRequest;
import org.cloudfoundry.uaa.ratelimit.RatelimitResponse;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;
import reactor.test.StepVerifier;

@SpringJUnitConfig(classes = RatelimitTestConfiguration.class)
public class UaaRatelimitTest {
    private static final Logger LOGGER = LoggerFactory.getLogger(UaaRatelimitTest.class);

    @Autowired private UaaClient adminUaaClient;

    @Test
    public void getRatelimit() {
        int envRatelimit;
        if (adminUaaClient instanceof ThrottlingUaaClient) {
            ThrottlingUaaClient throttlingClient = (ThrottlingUaaClient) adminUaaClient;
            envRatelimit = throttlingClient.getMaxRequestsPerSecond();
        } else {
            envRatelimit = 0;
        }

        StepVerifier.create(
                        adminUaaClient
                                .rateLimit()
                                .getRatelimit(RatelimitRequest.builder().build())
                                .timeout(Duration.ofSeconds(5)))
                .consumeNextWith(response -> getServerRatelimit(response, envRatelimit))
                .verifyComplete();
    }

    private void getServerRatelimit(RatelimitResponse response, int maxRequestsPerSecond) {
        Current curr = response.getCurrentData();
        if (curr == null) {
            LOGGER.info("UAA rate limit does not return data. Ignoring");
            return;
        }
        if (!"ACTIVE".equals(curr.getStatus())) {
            LOGGER.info(
                    "UaaRatelimitInitializer server ratelimit is not 'ACTIVE', but "
                            + curr.getStatus()
                            + ". Ignoring server value for ratelimit.");
            return;
        }
        Integer result = curr.getLimiterMappings();
        LOGGER.info(
                "Server uses uaa rate limiting. There are "
                        + result
                        + " mappings declared in file "
                        + response.getFromSource());
        if (maxRequestsPerSecond == 0) {
            LOGGER.warn(
                    "Ratelimiting is not set locally, set variable 'UAA_API_REQUEST_LIMIT' to a"
                            + " save value or you might experience http 429 responses.");
        }
    }
}
