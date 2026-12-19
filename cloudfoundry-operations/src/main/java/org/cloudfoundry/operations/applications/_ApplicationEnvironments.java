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

package org.cloudfoundry.operations.applications;

import org.cloudfoundry.AllowNulls;
import org.immutables.value.Value;

import java.util.Map;

/**
 * An environment of an application. Maps that the server did not return are empty.
 */
@Value.Immutable
abstract class _ApplicationEnvironments {

    /**
     * The running environment variables
     */
    @AllowNulls
    abstract Map<String, Object> getRunning();

    /**
     * The staging environment variables
     */
    @AllowNulls
    abstract Map<String, Object> getStaging();

    /**
     * The system provided environment variables
     */
    @AllowNulls
    abstract Map<String, Object> getSystemProvided();

    /**
     * The user defined environment variables
     */
    @AllowNulls
    abstract Map<String, Object> getUserProvided();

}
