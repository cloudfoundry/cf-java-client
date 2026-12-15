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

package org.cloudfoundry.client.v3.roles;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.fasterxml.jackson.databind.annotation.JsonDeserialize;
import org.cloudfoundry.Nullable;
import org.cloudfoundry.client.v3.Relationship;
import org.cloudfoundry.client.v3.ToOneRelationship;
import org.immutables.value.Value;

/**
 * The Role relationships
 */
@JsonDeserialize
@Value.Immutable
abstract class _RoleRelationships {

    /**
     * The organization relationship
     */
    @JsonProperty("organization")
    @Nullable
    abstract ToOneRelationship getOrganization();

    /**
     * The space relationship
     */
    @JsonProperty("space")
    @Nullable
    abstract ToOneRelationship getSpace();

    /**
     * The user relationship
     */
    @JsonProperty("user")
    abstract UserRelationship getUser();

    /**
     * Parent of the generated builder, keeps the previous signature of {@code user}
     */
    abstract static class Builder {

        /**
         * Sets the user relationship.
         *
         * @param user the relationship to the user
         * @return this builder
         */
        public abstract RoleRelationships.Builder user(UserRelationship user);

        /**
         * Sets the user relationship.
         *
         * @param user the relationship to the user
         * @return this builder
         * @deprecated use {@link #user(UserRelationship)}
         */
        @Deprecated
        public RoleRelationships.Builder user(ToOneRelationship user) {
            Relationship data = user.getData();
            return user(
                    UserRelationship.builder()
                            .data(
                                    data == null
                                            ? null
                                            : UserRelationshipData.builder().id(data.getId()).build())
                            .build());
        }
    }

}
