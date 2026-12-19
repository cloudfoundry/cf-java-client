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

import org.cloudfoundry.Nullable;
import org.immutables.value.Value;

/**
 * The request options for the application logs operation.
 * Uses Doppler under the hood. Recent logs ({@code recent=true}) are read from the Doppler
 * recentlogs endpoint, which only works with {@code Loggregator < 107.0}, shipped in
 * {@code CFD < 24.3} and {@code TAS < 4.0}.
 *
 * @deprecated Use {@link ApplicationLogsRequest} with
 *     {@link Applications#logs(ApplicationLogsRequest)} instead. It reads logs from Log Cache and
 *     returns {@link ApplicationLog} items instead of Doppler log messages.
 */
@Deprecated
@Value.Immutable
abstract class _LogsRequest {

    /**
     * The name of the application
     */
    abstract String getName();

    /**
     * Whether only recent logs should be retrieved
     */
    @Nullable
    abstract Boolean getRecent();

}
