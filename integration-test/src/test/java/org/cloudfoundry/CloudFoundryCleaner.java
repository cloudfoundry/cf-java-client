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

package org.cloudfoundry;

import static org.cloudfoundry.CloudFoundryVersion.PCF_1_12;
import static org.cloudfoundry.CloudFoundryVersion.PCF_2_1;

import com.github.zafarkhaja.semver.Version;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Supplier;
import javax.net.ssl.SSLException;
import org.cloudfoundry.client.CloudFoundryClient;
import org.cloudfoundry.client.v3.Metadata;
import org.cloudfoundry.client.v3.Relationship;
import org.cloudfoundry.client.v3.applications.Application;
import org.cloudfoundry.client.v3.applications.DeleteApplicationRequest;
import org.cloudfoundry.client.v3.applications.ListApplicationsRequest;
import org.cloudfoundry.client.v3.buildpacks.DeleteBuildpackRequest;
import org.cloudfoundry.client.v3.buildpacks.ListBuildpacksRequest;
import org.cloudfoundry.client.v3.domains.DeleteDomainRequest;
import org.cloudfoundry.client.v3.domains.DomainResource;
import org.cloudfoundry.client.v3.domains.ListDomainsRequest;
import org.cloudfoundry.client.v3.domains.UnshareDomainRequest;
import org.cloudfoundry.client.v3.featureflags.ListFeatureFlagsRequest;
import org.cloudfoundry.client.v3.featureflags.UpdateFeatureFlagRequest;
import org.cloudfoundry.client.v3.organizations.DeleteOrganizationRequest;
import org.cloudfoundry.client.v3.organizations.ListOrganizationsRequest;
import org.cloudfoundry.client.v3.quotas.organizations.ApplyOrganizationQuotaRequest;
import org.cloudfoundry.client.v3.quotas.organizations.DeleteOrganizationQuotaRequest;
import org.cloudfoundry.client.v3.quotas.organizations.ListOrganizationQuotasRequest;
import org.cloudfoundry.client.v3.quotas.spaces.DeleteSpaceQuotaRequest;
import org.cloudfoundry.client.v3.quotas.spaces.ListSpaceQuotasRequest;
import org.cloudfoundry.client.v3.quotas.spaces.RemoveSpaceQuotaRequest;
import org.cloudfoundry.client.v3.routes.DeleteRouteRequest;
import org.cloudfoundry.client.v3.routes.ListRoutesRequest;
import org.cloudfoundry.client.v3.securitygroups.DeleteSecurityGroupRequest;
import org.cloudfoundry.client.v3.securitygroups.ListSecurityGroupsRequest;
import org.cloudfoundry.client.v3.servicebindings.DeleteServiceBindingRequest;
import org.cloudfoundry.client.v3.servicebindings.ListServiceBindingsRequest;
import org.cloudfoundry.client.v3.servicebindings.ServiceBindingType;
import org.cloudfoundry.client.v3.servicebrokers.DeleteServiceBrokerRequest;
import org.cloudfoundry.client.v3.servicebrokers.ListServiceBrokersRequest;
import org.cloudfoundry.client.v3.serviceinstances.DeleteServiceInstanceRequest;
import org.cloudfoundry.client.v3.serviceinstances.ListServiceInstancesRequest;
import org.cloudfoundry.client.v3.serviceinstances.ListSharedSpacesRelationshipRequest;
import org.cloudfoundry.client.v3.serviceinstances.ListSharedSpacesRelationshipResponse;
import org.cloudfoundry.client.v3.serviceinstances.ServiceInstanceResource;
import org.cloudfoundry.client.v3.serviceinstances.ServiceInstanceType;
import org.cloudfoundry.client.v3.serviceinstances.UnshareServiceInstanceRequest;
import org.cloudfoundry.client.v3.serviceroutebindings.DeleteServiceRouteBindingRequest;
import org.cloudfoundry.client.v3.serviceroutebindings.ListServiceRouteBindingsRequest;
import org.cloudfoundry.client.v3.spaces.DeleteSpaceRequest;
import org.cloudfoundry.client.v3.spaces.GetSpaceRequest;
import org.cloudfoundry.client.v3.spaces.GetSpaceResponse;
import org.cloudfoundry.client.v3.spaces.ListSpacesRequest;
import org.cloudfoundry.client.v3.spaces.Space;
import org.cloudfoundry.client.v3.spaces.UpdateSpaceRequest;
import org.cloudfoundry.client.v3.spaces.UpdateSpaceResponse;
import org.cloudfoundry.client.v3.stacks.DeleteStackRequest;
import org.cloudfoundry.client.v3.stacks.ListStacksRequest;
import org.cloudfoundry.client.v3.users.UserResource;
import org.cloudfoundry.networking.NetworkingClient;
import org.cloudfoundry.networking.v1.policies.DeletePoliciesRequest;
import org.cloudfoundry.networking.v1.policies.Destination;
import org.cloudfoundry.networking.v1.policies.ListPoliciesRequest;
import org.cloudfoundry.networking.v1.policies.ListPoliciesResponse;
import org.cloudfoundry.networking.v1.policies.Policy;
import org.cloudfoundry.networking.v1.policies.Ports;
import org.cloudfoundry.networking.v1.policies.Source;
import org.cloudfoundry.uaa.UaaClient;
import org.cloudfoundry.uaa.clients.DeleteClientRequest;
import org.cloudfoundry.uaa.clients.ListClientsRequest;
import org.cloudfoundry.uaa.groups.DeleteGroupRequest;
import org.cloudfoundry.uaa.groups.Group;
import org.cloudfoundry.uaa.groups.ListGroupsRequest;
import org.cloudfoundry.uaa.groups.MemberSummary;
import org.cloudfoundry.uaa.identityproviders.DeleteIdentityProviderRequest;
import org.cloudfoundry.uaa.identityproviders.ListIdentityProvidersRequest;
import org.cloudfoundry.uaa.identityproviders.ListIdentityProvidersResponse;
import org.cloudfoundry.uaa.identityzones.DeleteIdentityZoneRequest;
import org.cloudfoundry.uaa.identityzones.ListIdentityZonesRequest;
import org.cloudfoundry.uaa.identityzones.ListIdentityZonesResponse;
import org.cloudfoundry.uaa.users.DeleteUserRequest;
import org.cloudfoundry.uaa.users.ListUsersRequest;
import org.cloudfoundry.util.FluentMap;
import org.cloudfoundry.util.JobUtils;
import org.cloudfoundry.util.PaginationUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;

final class CloudFoundryCleaner implements InitializingBean, DisposableBean {

    private static boolean cleanSlateEnvironment = false;

    private static final Logger LOGGER = LoggerFactory.getLogger("cloudfoundry-client.test");

    private static final boolean RUN_V2_CLEANUP = RequiresV2Api.V2ApiCondition.isEnabled();

    private static final Map<String, Boolean> STANDARD_FEATURE_FLAGS =
            FluentMap.<String, Boolean>builder()
                    .entry("app_bits_upload", true)
                    .entry("app_scaling", true)
                    .entry("diego_docker", true)
                    .entry("private_domain_creation", true)
                    .entry("route_creation", true)
                    .entry("service_instance_creation", true)
                    .entry("service_instance_sharing", true)
                    .entry("set_roles_by_username", true)
                    .entry("unset_roles_by_username", true)
                    .entry("user_org_creation", false)
                    .build();

    private final CloudFoundryClient cloudFoundryClient;

    private final NameFactory nameFactory;

    private final NetworkingClient networkingClient;

    private final Version serverVersion;

    private final UaaClient uaaClient;

    CloudFoundryCleaner(
            CloudFoundryClient cloudFoundryClient,
            NameFactory nameFactory,
            NetworkingClient networkingClient,
            Version serverVersion,
            UaaClient uaaClient) {
        this.cloudFoundryClient = cloudFoundryClient;
        this.nameFactory = nameFactory;
        this.networkingClient = networkingClient;
        this.serverVersion = serverVersion;
        this.uaaClient = uaaClient;
    }

    /**
     * Once at the beginning of the whole test suite, clean up the environment. It should only ever happen
     * once, hence the static init variable.
     */
    @Override
    public void afterPropertiesSet() {
        if (!cleanSlateEnvironment) {
            LOGGER.info(
                    "Performing clean slate cleanup. Should happen once per integration test run.");
            this.clean();
            cleanSlateEnvironment = true;
        }
    }

    @Override
    public void destroy() {
        this.clean();
    }

    void clean() {
        if (!RUN_V2_CLEANUP) {
            LOGGER.info("Skipping V2 API cleanup operations (SKIP_V2_TESTS=true)");
            // Only run V3, UAA and networking cleanup operations
            Flux.empty()
                    .thenMany(
                            Mono.when( // No prerequisites - V3/UAA/networking only
                                    cleanClients(this.uaaClient, this.nameFactory),
                                    cleanGroups(this.uaaClient, this.nameFactory),
                                    cleanIdentityProviders(this.uaaClient, this.nameFactory),
                                    cleanIdentityZones(this.uaaClient, this.nameFactory),
                                    cleanNetworkingPolicies(
                                            this.networkingClient,
                                            this.nameFactory,
                                            this.serverVersion),
                                    cleanUsersV3(this.cloudFoundryClient, this.nameFactory)))
                    .thenMany(
                            Mono.when(
                                    cleanApplicationsV3(this.cloudFoundryClient, this.nameFactory),
                                    cleanUsers(this.uaaClient, this.nameFactory)))
                    .retryWhen(Retry.max(5).filter(SSLException.class::isInstance))
                    .doOnSubscribe(s -> LOGGER.debug(">> CLEANUP (V3 only) <<"))
                    .doOnComplete(() -> LOGGER.debug("<< CLEANUP (V3 only) >>"))
                    .then()
                    .block(Duration.ofMinutes(30));
            return;
        }

        Flux.empty()
                .thenMany(
                        Mono.when( // Before Routes
                                cleanServiceInstances(
                                        this.cloudFoundryClient,
                                        this.nameFactory,
                                        this.serverVersion),
                                cleanUserProvidedServiceInstances(
                                        this.cloudFoundryClient, this.nameFactory)))
                .thenMany(
                        Mono.when( // No prerequisites
                                cleanBuildpacks(this.cloudFoundryClient, this.nameFactory),
                                cleanClients(this.uaaClient, this.nameFactory),
                                cleanFeatureFlags(this.cloudFoundryClient),
                                cleanGroups(this.uaaClient, this.nameFactory),
                                cleanIdentityProviders(this.uaaClient, this.nameFactory),
                                cleanIdentityZones(this.uaaClient, this.nameFactory),
                                cleanNetworkingPolicies(
                                        this.networkingClient,
                                        this.nameFactory,
                                        this.serverVersion),
                                cleanRoutes(this.cloudFoundryClient, this.nameFactory),
                                cleanSecurityGroups(this.cloudFoundryClient, this.nameFactory),
                                cleanServiceBrokers(this.cloudFoundryClient, this.nameFactory),
                                cleanSpaceQuotaDefinitions(
                                        this.cloudFoundryClient, this.nameFactory),
                                cleanStacks(this.cloudFoundryClient, this.nameFactory),
                                cleanUsersV3(this.cloudFoundryClient, this.nameFactory)))
                .thenMany(
                        Mono.when(
                                cleanApplicationsV3(this.cloudFoundryClient, this.nameFactory),
                                cleanUsers(this.uaaClient, this.nameFactory) // After CF Users
                                ))
                .thenMany(
                        Mono.when( // After Routes/Applications
                                cleanPrivateDomains(this.cloudFoundryClient, this.nameFactory),
                                cleanSharedDomains(this.cloudFoundryClient, this.nameFactory),
                                cleanSpaces(this.cloudFoundryClient, this.nameFactory)))
                .thenMany(
                        cleanOrganizations(
                                this.cloudFoundryClient, this.nameFactory)) // After Spaces
                .thenMany(
                        cleanOrganizationQuotaDefinitions(
                                this.cloudFoundryClient, this.nameFactory)) // After Organizations
                .retryWhen(Retry.max(5).filter(SSLException.class::isInstance))
                .doOnSubscribe(s -> LOGGER.debug(">> CLEANUP <<"))
                .doOnComplete(() -> LOGGER.debug("<< CLEANUP >>"))
                .then()
                .block(Duration.ofMinutes(30));
    }

    private static Flux<Void> cleanApplicationsV3(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .applicationsV3()
                                        .list(ListApplicationsRequest.builder().page(page).build()))
                .filter(application -> nameFactory.isApplicationName(application.getName()))
                .delayUntil(
                        application ->
                                removeApplicationServiceBindings(cloudFoundryClient, application))
                .flatMap(
                        application ->
                                cloudFoundryClient
                                        .applicationsV3()
                                        .delete(
                                                DeleteApplicationRequest.builder()
                                                        .applicationId(application.getId())
                                                        .build())
                                        .then()
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete V3 application"
                                                                        + " {}",
                                                                application.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanBuildpacks(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .buildpacksV3()
                                        .list(ListBuildpacksRequest.builder().page(page).build()))
                .filter(buildpack -> nameFactory.isBuildpackName(buildpack.getName()))
                .flatMap(
                        buildpack ->
                                cloudFoundryClient
                                        .buildpacksV3()
                                        .delete(
                                                DeleteBuildpackRequest.builder()
                                                        .buildpackId(buildpack.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete buildpack "
                                                                        + buildpack.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete buildpack {}",
                                                                buildpack.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanClients(UaaClient uaaClient, NameFactory nameFactory) {
        return PaginationUtils.requestUaaResources(
                        startIndex ->
                                uaaClient
                                        .clients()
                                        .list(
                                                ListClientsRequest.builder()
                                                        .startIndex(startIndex)
                                                        .build()))
                .filter(client -> nameFactory.isClientId(client.getClientId()))
                .flatMap(
                        client ->
                                uaaClient
                                        .clients()
                                        .delete(
                                                DeleteClientRequest.builder()
                                                        .clientId(client.getClientId())
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete client {}",
                                                                client.getName(),
                                                                t))
                                        .then());
    }

    private static Flux<Void> cleanFeatureFlags(CloudFoundryClient cloudFoundryClient) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .featureFlagsV3()
                                        .list(ListFeatureFlagsRequest.builder().page(page).build()))
                .filter(featureFlag -> STANDARD_FEATURE_FLAGS.containsKey(featureFlag.getName()))
                .filter(
                        featureFlag ->
                                STANDARD_FEATURE_FLAGS.get(featureFlag.getName())
                                        != featureFlag.getEnabled())
                .flatMap(
                        featureFlag ->
                                cloudFoundryClient
                                        .featureFlagsV3()
                                        .update(
                                                UpdateFeatureFlagRequest.builder()
                                                        .name(featureFlag.getName())
                                                        .enabled(
                                                                STANDARD_FEATURE_FLAGS.get(
                                                                        featureFlag.getName()))
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to set feature flag {} to"
                                                                        + " {}",
                                                                featureFlag.getName(),
                                                                STANDARD_FEATURE_FLAGS.get(
                                                                        featureFlag.getName()),
                                                                t))
                                        .then());
    }

    private static Flux<Void> cleanGroups(UaaClient uaaClient, NameFactory nameFactory) {
        return PaginationUtils.requestUaaResources(
                        startIndex ->
                                uaaClient
                                        .groups()
                                        .list(
                                                ListGroupsRequest.builder()
                                                        .startIndex(startIndex)
                                                        .build()))
                .filter(group -> nameFactory.isGroupName(group.getDisplayName()))
                .sort(
                        (group1, group2) -> {
                            if (containsMember(group1, group2)) {
                                return -1;
                            } else if (containsMember(group2, group1)) {
                                return 1;
                            } else {
                                return 0;
                            }
                        })
                .concatMap(
                        group ->
                                uaaClient
                                        .groups()
                                        .delete(
                                                DeleteGroupRequest.builder()
                                                        .groupId(group.getId())
                                                        .version("*")
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete group {}",
                                                                group.getDisplayName(),
                                                                t))
                                        .then());
    }

    private static Flux<Void> cleanIdentityProviders(UaaClient uaaClient, NameFactory nameFactory) {
        return uaaClient
                .identityProviders()
                .list(ListIdentityProvidersRequest.builder().build())
                .flatMapIterable(ListIdentityProvidersResponse::getIdentityProviders)
                .filter(provider -> nameFactory.isIdentityProviderName(provider.getName()))
                .flatMap(
                        provider ->
                                uaaClient
                                        .identityProviders()
                                        .delete(
                                                DeleteIdentityProviderRequest.builder()
                                                        .identityProviderId(provider.getId())
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete identity provider"
                                                                        + " {}",
                                                                provider.getName(),
                                                                t))
                                        .then());
    }

    private static Flux<Void> cleanIdentityZones(UaaClient uaaClient, NameFactory nameFactory) {
        return uaaClient
                .identityZones()
                .list(ListIdentityZonesRequest.builder().build())
                .flatMapIterable(ListIdentityZonesResponse::getIdentityZones)
                .filter(zone -> nameFactory.isIdentityZoneName(zone.getName()))
                .flatMap(
                        zone ->
                                uaaClient
                                        .identityZones()
                                        .delete(
                                                DeleteIdentityZoneRequest.builder()
                                                        .identityZoneId(zone.getId())
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete identity zone {}",
                                                                zone.getName(),
                                                                t))
                                        .then());
    }

    private static Flux<Void> cleanNetworkingPolicies(
            NetworkingClient networkingClient, NameFactory nameFactory, Version serverVersion) {
        return ifCfVersion(
                PCF_1_12,
                serverVersion,
                () ->
                        networkingClient
                                .policies()
                                .list(ListPoliciesRequest.builder().build())
                                .flatMapIterable(ListPoliciesResponse::getPolicies)
                                .filter(
                                        policy ->
                                                nameFactory.isPort(
                                                        policy.getDestination()
                                                                .getPorts()
                                                                .getStart()))
                                .filter(
                                        policy ->
                                                nameFactory.isPort(
                                                        policy.getDestination()
                                                                .getPorts()
                                                                .getEnd()))
                                .flatMap(
                                        policy ->
                                                networkingClient
                                                        .policies()
                                                        .delete(
                                                                DeletePoliciesRequest.builder()
                                                                        .policy(
                                                                                Policy.builder()
                                                                                        .destination(
                                                                                                Destination
                                                                                                        .builder()
                                                                                                        .id(
                                                                                                                policy.getDestination()
                                                                                                                        .getId())
                                                                                                        .ports(
                                                                                                                Ports
                                                                                                                        .builder()
                                                                                                                        .end(
                                                                                                                                policy.getDestination()
                                                                                                                                        .getPorts()
                                                                                                                                        .getEnd())
                                                                                                                        .start(
                                                                                                                                policy.getDestination()
                                                                                                                                        .getPorts()
                                                                                                                                        .getStart())
                                                                                                                        .build())
                                                                                                        .protocol(
                                                                                                                policy.getDestination()
                                                                                                                        .getProtocol())
                                                                                                        .build())
                                                                                        .source(
                                                                                                Source
                                                                                                        .builder()
                                                                                                        .id(
                                                                                                                policy.getSource()
                                                                                                                        .getId())
                                                                                                        .build())
                                                                                        .build())
                                                                        .build())
                                                        .doOnError(
                                                                t ->
                                                                        LOGGER.error(
                                                                                "Unable to delete"
                                                                                    + " networking"
                                                                                    + " policy"
                                                                                    + " between {}"
                                                                                    + " and {}",
                                                                                policy.getSource()
                                                                                        .getId(),
                                                                                policy.getDestination()
                                                                                        .getId(),
                                                                                t))
                                                        .then()));
    }

    private static Flux<Void> cleanOrganizationQuotaDefinitions(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .organizationQuotasV3()
                                        .list(
                                                ListOrganizationQuotasRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(quota -> nameFactory.isQuotaDefinitionName(quota.getName()))
                .delayUntil(
                        quota ->
                                Flux.fromIterable(
                                                quota.getRelationships().getOrganizations() != null
                                                        ? quota.getRelationships()
                                                                .getOrganizations()
                                                                .getData()
                                                        : java.util.Collections.emptyList())
                                        .flatMap(
                                                org ->
                                                        cloudFoundryClient
                                                                .organizationQuotasV3()
                                                                .apply(
                                                                        ApplyOrganizationQuotaRequest
                                                                                .builder()
                                                                                .organizationQuotaId(
                                                                                        quota
                                                                                                .getId())
                                                                                .build())
                                                                .doOnError(
                                                                        t ->
                                                                                LOGGER.error(
                                                                                        "Unable to"
                                                                                            + " remove"
                                                                                            + " organization"
                                                                                            + " quota"
                                                                                            + " {} from"
                                                                                            + " org {}",
                                                                                        quota
                                                                                                .getName(),
                                                                                        org.getId(),
                                                                                        t))))
                .flatMap(
                        quota ->
                                cloudFoundryClient
                                        .organizationQuotasV3()
                                        .delete(
                                                DeleteOrganizationQuotaRequest.builder()
                                                        .organizationQuotaId(quota.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete organization quota"
                                                                        + " definition "
                                                                        + quota.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete organization"
                                                                        + " quota definition {}",
                                                                quota.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanOrganizations(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .organizationsV3()
                                        .list(
                                                ListOrganizationsRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(organization -> nameFactory.isOrganizationName(organization.getName()))
                .flatMap(
                        organization ->
                                cloudFoundryClient
                                        .organizationsV3()
                                        .delete(
                                                DeleteOrganizationRequest.builder()
                                                        .organizationId(organization.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete organization "
                                                                        + organization.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete organization {}",
                                                                organization.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanPrivateDomains(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .list(ListDomainsRequest.builder().page(page).build()))
                .filter(domain -> domain.getRelationships().getOrganization().getData() != null)
                .filter(domain -> nameFactory.isDomainName(domain.getName()))
                .delayUntil(domain -> unshareDomain(cloudFoundryClient, domain))
                .flatMap(
                        domain ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .delete(
                                                DeleteDomainRequest.builder()
                                                        .domainId(domain.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete private domain "
                                                                        + domain.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete private domain"
                                                                        + " {}",
                                                                domain.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanRoutes(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return getAllDomains(cloudFoundryClient)
                .flatMapMany(
                        domains ->
                                PaginationUtils.requestClientV3Resources(
                                                page ->
                                                        cloudFoundryClient
                                                                .routesV3()
                                                                .list(
                                                                        ListRoutesRequest.builder()
                                                                                .page(page)
                                                                                .build()))
                                        .filter(
                                                route -> {
                                                    String domainId =
                                                            route.getRelationships()
                                                                    .getDomain()
                                                                    .getData()
                                                                    .getId();
                                                    return nameFactory.isDomainName(
                                                                    domains.get(domainId))
                                                            || nameFactory.isApplicationName(
                                                                    route.getHost())
                                                            || nameFactory.isHostName(
                                                                    route.getHost());
                                                })
                                        .flatMap(
                                                route ->
                                                        cloudFoundryClient
                                                                .routesV3()
                                                                .delete(
                                                                        DeleteRouteRequest.builder()
                                                                                .routeId(
                                                                                        route
                                                                                                .getId())
                                                                                .build())
                                                                .flatMap(
                                                                        jobId ->
                                                                                JobUtils
                                                                                        .waitForCompletion(
                                                                                                cloudFoundryClient,
                                                                                                Duration
                                                                                                        .ofMinutes(
                                                                                                                5),
                                                                                                jobId,
                                                                                                "delete"
                                                                                                    + " route"
                                                                                                    + " "
                                                                                                        + route
                                                                                                                .getHost()
                                                                                                        + "."
                                                                                                        + domains
                                                                                                                .get(
                                                                                                                        route.getRelationships()
                                                                                                                                .getDomain()
                                                                                                                                .getData()
                                                                                                                                .getId())))
                                                                .doOnError(
                                                                        t ->
                                                                                LOGGER.error(
                                                                                        "Unable to"
                                                                                            + " delete"
                                                                                            + " route"
                                                                                            + " {}.{}:{}{}",
                                                                                        route
                                                                                                .getHost(),
                                                                                        domains.get(
                                                                                                route.getRelationships()
                                                                                                        .getDomain()
                                                                                                        .getData()
                                                                                                        .getId()),
                                                                                        route
                                                                                                .getPort(),
                                                                                        route
                                                                                                .getPath(),
                                                                                        t))));
    }

    private static Flux<Void> cleanSecurityGroups(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .securityGroupsV3()
                                        .list(
                                                ListSecurityGroupsRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(securityGroup -> nameFactory.isSecurityGroupName(securityGroup.getName()))
                .flatMap(
                        securityGroup ->
                                cloudFoundryClient
                                        .securityGroupsV3()
                                        .delete(
                                                DeleteSecurityGroupRequest.builder()
                                                        .securityGroupId(securityGroup.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete security group "
                                                                        + securityGroup.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete security group"
                                                                        + " {}",
                                                                securityGroup.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanServiceBrokers(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceBrokersV3()
                                        .list(
                                                ListServiceBrokersRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(serviceBroker -> nameFactory.isServiceBrokerName(serviceBroker.getName()))
                .flatMap(
                        serviceBroker ->
                                cloudFoundryClient
                                        .serviceBrokersV3()
                                        .delete(
                                                DeleteServiceBrokerRequest.builder()
                                                        .serviceBrokerId(serviceBroker.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete service broker "
                                                                        + serviceBroker.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete service broker"
                                                                        + " {}",
                                                                serviceBroker.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanServiceInstances(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory, Version serverVersion) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceInstancesV3()
                                        .list(
                                                ListServiceInstancesRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(serviceInstance -> ServiceInstanceType.MANAGED == serviceInstance.getType())
                .filter(
                        serviceInstance ->
                                nameFactory.isServiceInstanceName(serviceInstance.getName()))
                .delayUntil(
                        serviceInstance ->
                                removeRouteAssociations(cloudFoundryClient, serviceInstance))
                .delayUntil(
                        serviceInstance ->
                                removeServiceInstanceServiceBindings(
                                        cloudFoundryClient, serviceInstance))
                .delayUntil(
                        serviceInstance -> removeServiceKeys(cloudFoundryClient, serviceInstance))
                .delayUntil(
                        serviceInstance ->
                                removeServiceShares(
                                        cloudFoundryClient, serviceInstance, serverVersion))
                .flatMap(
                        serviceInstance ->
                                cloudFoundryClient
                                        .serviceInstancesV3()
                                        .delete(
                                                DeleteServiceInstanceRequest.builder()
                                                        .serviceInstanceId(serviceInstance.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        jobId.map(
                                                                        id ->
                                                                                JobUtils
                                                                                        .waitForCompletion(
                                                                                                cloudFoundryClient,
                                                                                                Duration
                                                                                                        .ofMinutes(
                                                                                                                5),
                                                                                                id,
                                                                                                "delete"
                                                                                                    + " service"
                                                                                                    + " instance"
                                                                                                    + " "
                                                                                                        + serviceInstance
                                                                                                                .getName()))
                                                                .orElse(Mono.empty()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete service instance"
                                                                        + " {}",
                                                                serviceInstance.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanSharedDomains(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .list(ListDomainsRequest.builder().page(page).build()))
                .filter(domain -> domain.getRelationships().getOrganization().getData() == null)
                .filter(domain -> nameFactory.isDomainName(domain.getName()))
                .delayUntil(domain -> unshareDomain(cloudFoundryClient, domain))
                .flatMap(
                        domain ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .delete(
                                                DeleteDomainRequest.builder()
                                                        .domainId(domain.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete shared domain "
                                                                        + domain.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete domain {}",
                                                                domain.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanSpaceQuotaDefinitions(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .spaceQuotasV3()
                                        .list(ListSpaceQuotasRequest.builder().page(page).build()))
                .filter(quota -> nameFactory.isQuotaDefinitionName(quota.getName()))
                .delayUntil(
                        quota ->
                                Flux.fromIterable(
                                                quota.getRelationships().getSpaces() != null
                                                        ? quota.getRelationships()
                                                                .getSpaces()
                                                                .getData()
                                                        : java.util.Collections.emptyList())
                                        .flatMap(
                                                space ->
                                                        cloudFoundryClient
                                                                .spaceQuotasV3()
                                                                .remove(
                                                                        RemoveSpaceQuotaRequest
                                                                                .builder()
                                                                                .spaceQuotaId(
                                                                                        quota
                                                                                                .getId())
                                                                                .spaceId(
                                                                                        space
                                                                                                .getId())
                                                                                .build())
                                                                .doOnError(
                                                                        t ->
                                                                                LOGGER.error(
                                                                                        "Unable to"
                                                                                            + " remove"
                                                                                            + " space"
                                                                                            + " quota"
                                                                                            + " {} from"
                                                                                            + " space"
                                                                                            + " {}",
                                                                                        quota
                                                                                                .getName(),
                                                                                        space
                                                                                                .getId(),
                                                                                        t))))
                .flatMap(
                        quota ->
                                cloudFoundryClient
                                        .spaceQuotasV3()
                                        .delete(
                                                DeleteSpaceQuotaRequest.builder()
                                                        .spaceQuotaId(quota.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete space quota definition "
                                                                        + quota.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete space quota"
                                                                        + " definition {}",
                                                                quota.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanSpaces(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .spacesV3()
                                        .list(ListSpacesRequest.builder().page(page).build()))
                .filter(space -> nameFactory.isSpaceName(space.getName()))
                .delayUntil(
                        space ->
                                removeSpaceMetadata(
                                        cloudFoundryClient,
                                        space)) // TODO: Remove once the delete spaces endpoint
                // handles spaces with metadata
                .flatMap(
                        space ->
                                cloudFoundryClient
                                        .spacesV3()
                                        .delete(
                                                DeleteSpaceRequest.builder()
                                                        .spaceId(space.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete space " + space.getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete space {}",
                                                                space.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanStacks(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .stacksV3()
                                        .list(ListStacksRequest.builder().page(page).build()))
                .filter(stack -> nameFactory.isStackName(stack.getName()))
                .flatMap(
                        stack ->
                                cloudFoundryClient
                                        .stacksV3()
                                        .delete(
                                                DeleteStackRequest.builder()
                                                        .stackId(stack.getId())
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete stack {}",
                                                                stack.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanUserProvidedServiceInstances(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceInstancesV3()
                                        .list(
                                                ListServiceInstancesRequest.builder()
                                                        .page(page)
                                                        .build()))
                .filter(
                        serviceInstance ->
                                ServiceInstanceType.USER_PROVIDED == serviceInstance.getType())
                .filter(
                        serviceInstance ->
                                nameFactory.isServiceInstanceName(serviceInstance.getName()))
                .delayUntil(
                        serviceInstance ->
                                removeRouteAssociations(cloudFoundryClient, serviceInstance))
                .delayUntil(
                        serviceInstance ->
                                removeUserProvidedServiceInstanceServiceBindings(
                                        cloudFoundryClient, serviceInstance))
                .flatMap(
                        serviceInstance ->
                                cloudFoundryClient
                                        .serviceInstancesV3()
                                        .delete(
                                                DeleteServiceInstanceRequest.builder()
                                                        .serviceInstanceId(serviceInstance.getId())
                                                        .build())
                                        .then()
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete user provided"
                                                                        + " service instance {}",
                                                                serviceInstance.getName(),
                                                                t)));
    }

    private static Flux<Void> cleanUsersV3(
            CloudFoundryClient cloudFoundryClient, NameFactory nameFactory) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .usersV3()
                                        .list(
                                                org.cloudfoundry.client.v3.users.ListUsersRequest
                                                        .builder()
                                                        .page(page)
                                                        .build()))
                .filter(resource -> isCleanable(nameFactory, resource))
                .map(UserResource::getId)
                .flatMap(
                        userId ->
                                cloudFoundryClient
                                        .usersV3()
                                        .delete(
                                                org.cloudfoundry.client.v3.users.DeleteUserRequest
                                                        .builder()
                                                        .userId(userId)
                                                        .build())
                                        .then()
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete user {}",
                                                                userId,
                                                                t)));
    }

    private static Flux<Void> cleanUsers(UaaClient uaaClient, NameFactory nameFactory) {
        return PaginationUtils.requestUaaResources(
                        startIndex ->
                                uaaClient
                                        .users()
                                        .list(
                                                ListUsersRequest.builder()
                                                        .startIndex(startIndex)
                                                        .build()))
                .filter(user -> nameFactory.isUserName(user.getUserName()))
                .flatMap(
                        user ->
                                uaaClient
                                        .users()
                                        .delete(
                                                DeleteUserRequest.builder()
                                                        .userId(user.getId())
                                                        .version("*")
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to delete user {}",
                                                                user.getName(),
                                                                t))
                                        .then());
    }

    private static boolean containsMember(Group group, Group candidate) {
        return group.getMembers().stream()
                .map(MemberSummary::getMemberId)
                .anyMatch(id -> candidate.getId().equals(id));
    }

    private static Mono<Map<String, String>> getAllDomains(CloudFoundryClient cloudFoundryClient) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .list(ListDomainsRequest.builder().page(page).build()))
                .collectMap(DomainResource::getId, DomainResource::getName);
    }

    private static Flux<Void> ifCfVersion(
            CloudFoundryVersion expectedVersion,
            Version serverVersion,
            Supplier<Flux<Void>> supplier) {
        return serverVersion.isLowerThan(expectedVersion.getVersion())
                ? Flux.empty()
                : supplier.get();
    }

    private static boolean isCleanable(NameFactory nameFactory, UserResource resource) {
        return nameFactory.isUserId(resource.getId())
                || nameFactory.isUserName(resource.getUsername());
    }

    private static Flux<Void> removeApplicationServiceBindings(
            CloudFoundryClient cloudFoundryClient, Application application) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .list(
                                                ListServiceBindingsRequest.builder()
                                                        .page(page)
                                                        .applicationId(application.getId())
                                                        .build()))
                .flatMap(
                        serviceBinding ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .delete(
                                                DeleteServiceBindingRequest.builder()
                                                        .serviceBindingId(serviceBinding.getId())
                                                        .build())
                                        .then()
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to remove service binding"
                                                                        + " from {}",
                                                                application.getName(),
                                                                t)));
    }

    private static Flux<Void> removeRouteAssociations(
            CloudFoundryClient cloudFoundryClient, ServiceInstanceResource serviceInstance) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceRouteBindingsV3()
                                        .list(
                                                ListServiceRouteBindingsRequest.builder()
                                                        .serviceInstanceId(serviceInstance.getId())
                                                        .page(page)
                                                        .build()))
                .flatMap(
                        binding ->
                                cloudFoundryClient
                                        .serviceRouteBindingsV3()
                                        .delete(
                                                DeleteServiceRouteBindingRequest.builder()
                                                        .serviceRouteBindingId(binding.getId())
                                                        .build())
                                        .flatMap(
                                                response ->
                                                        response.getJobId()
                                                                .map(
                                                                        jobId ->
                                                                                JobUtils
                                                                                        .waitForCompletion(
                                                                                                cloudFoundryClient,
                                                                                                Duration
                                                                                                        .ofMinutes(
                                                                                                                5),
                                                                                                jobId))
                                                                .orElse(Mono.empty()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to remove route binding"
                                                                        + " from {}",
                                                                serviceInstance.getName(),
                                                                t)));
    }

    private static Flux<Void> removeServiceInstanceServiceBindings(
            CloudFoundryClient cloudFoundryClient, ServiceInstanceResource serviceInstance) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .list(
                                                ListServiceBindingsRequest.builder()
                                                        .page(page)
                                                        .serviceInstanceId(serviceInstance.getId())
                                                        .type(ServiceBindingType.APPLICATION)
                                                        .build()))
                .flatMap(
                        serviceBinding ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .delete(
                                                DeleteServiceBindingRequest.builder()
                                                        .serviceBindingId(serviceBinding.getId())
                                                        .build())
                                        .then()
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to remove service binding"
                                                                        + " from {}",
                                                                serviceInstance.getName(),
                                                                t)));
    }

    private static Flux<Void> removeServiceKeys(
            CloudFoundryClient cloudFoundryClient, ServiceInstanceResource serviceInstance) {
        return PaginationUtils.requestClientV3Resources(
                        page ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .list(
                                                ListServiceBindingsRequest.builder()
                                                        .page(page)
                                                        .serviceInstanceId(serviceInstance.getId())
                                                        .type(ServiceBindingType.KEY)
                                                        .build()))
                .flatMap(
                        serviceKey ->
                                cloudFoundryClient
                                        .serviceBindingsV3()
                                        .delete(
                                                DeleteServiceBindingRequest.builder()
                                                        .serviceBindingId(serviceKey.getId())
                                                        .build())
                                        .flatMap(
                                                jobId ->
                                                        JobUtils.waitForCompletion(
                                                                cloudFoundryClient,
                                                                Duration.ofMinutes(5),
                                                                jobId,
                                                                "delete service key "
                                                                        + serviceKey.getId()
                                                                        + " (name: "
                                                                        + serviceKey.getName()
                                                                        + ") from service instance "
                                                                        + serviceInstance
                                                                                .getName()))
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to remove service key"
                                                                        + " from {}",
                                                                serviceInstance.getName(),
                                                                t)));
    }

    private static Flux<Void> removeServiceShares(
            CloudFoundryClient cloudFoundryClient,
            ServiceInstanceResource serviceInstance,
            Version serverVersion) {
        return ifCfVersion(
                PCF_2_1,
                serverVersion,
                () ->
                        cloudFoundryClient
                                .serviceInstancesV3()
                                .listSharedSpacesRelationship(
                                        ListSharedSpacesRelationshipRequest.builder()
                                                .serviceInstanceId(serviceInstance.getId())
                                                .build())
                                .flatMapIterable(ListSharedSpacesRelationshipResponse::getData)
                                .map(Relationship::getId)
                                .flatMap(
                                        spaceId ->
                                                requestUnshareServiceInstance(
                                                                cloudFoundryClient,
                                                                serviceInstance,
                                                                spaceId)
                                                        .doOnError(
                                                                t ->
                                                                        LOGGER.error(
                                                                                "Unable to remove"
                                                                                    + " service"
                                                                                    + " share from"
                                                                                    + " {}",
                                                                                serviceInstance
                                                                                        .getName(),
                                                                                t))));
    }

    private static Mono<UpdateSpaceResponse> removeSpaceMetadata(
            CloudFoundryClient cloudFoundryClient, Space space) {
        return cloudFoundryClient
                .spacesV3()
                .get(GetSpaceRequest.builder().spaceId(space.getId()).build())
                .map(GetSpaceResponse::getMetadata)
                .flatMap(
                        metadata -> {
                            if (metadata.getAnnotations().isEmpty()
                                    && metadata.getLabels().isEmpty()) {
                                return Mono.empty();
                            }

                            Map<String, String> annotations =
                                    new HashMap<>(metadata.getAnnotations());
                            Map<String, String> labels = new HashMap<>(metadata.getLabels());

                            annotations.replaceAll((k, v) -> null);
                            labels.replaceAll((k, v) -> null);

                            return requestUpdateSpace(
                                            cloudFoundryClient, annotations, labels, space.getId())
                                    .doOnError(
                                            t ->
                                                    LOGGER.error(
                                                            "Unable to remove metadata from {}",
                                                            space.getName()));
                        });
    }

    private static Flux<Void> removeUserProvidedServiceInstanceServiceBindings(
            CloudFoundryClient cloudFoundryClient, ServiceInstanceResource serviceInstance) {
        return removeServiceInstanceServiceBindings(cloudFoundryClient, serviceInstance);
    }

    private static Mono<Void> requestUnshareServiceInstance(
            CloudFoundryClient cloudFoundryClient,
            ServiceInstanceResource serviceInstance,
            String spaceId) {
        return cloudFoundryClient
                .serviceInstancesV3()
                .unshare(
                        UnshareServiceInstanceRequest.builder()
                                .serviceInstanceId(serviceInstance.getId())
                                .spaceId(spaceId)
                                .build());
    }

    private static Mono<UpdateSpaceResponse> requestUpdateSpace(
            CloudFoundryClient cloudFoundryClient,
            Map<String, String> annotations,
            Map<String, String> labels,
            String spaceId) {
        return cloudFoundryClient
                .spacesV3()
                .update(
                        UpdateSpaceRequest.builder()
                                .metadata(
                                        Metadata.builder()
                                                .annotations(annotations)
                                                .labels(labels)
                                                .build())
                                .spaceId(spaceId)
                                .build());
    }

    private static Flux<Void> unshareDomain(
            CloudFoundryClient cloudFoundryClient, DomainResource domain) {
        return Flux.fromIterable(
                        domain.getRelationships().getSharedOrganizations() != null
                                ? domain.getRelationships().getSharedOrganizations().getData()
                                : java.util.Collections.emptyList())
                .flatMap(
                        org ->
                                cloudFoundryClient
                                        .domainsV3()
                                        .unshare(
                                                UnshareDomainRequest.builder()
                                                        .domainId(domain.getId())
                                                        .organizationId(org.getId())
                                                        .build())
                                        .doOnError(
                                                t ->
                                                        LOGGER.error(
                                                                "Unable to unshare domain {} from"
                                                                        + " org {}",
                                                                domain.getName(),
                                                                org.getId(),
                                                                t)));
    }
}
