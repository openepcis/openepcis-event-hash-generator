/*
 * Copyright 2022-2026 benelog GmbH & Co. KG
 *
 *     Licensed under the Apache License, Version 2.0 (the "License");
 *     you may not use this file except in compliance with the License.
 *     You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 *     Unless required by applicable law or agreed to in writing, software
 *     distributed under the License is distributed on an "AS IS" BASIS,
 *     WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *     See the License for the specific language governing permissions and
 *     limitations under the License.
 */
package io.openepcis.eventhash.runtime;

import io.openepcis.constants.CBVVersion;
import io.openepcis.eventhash.CbvBehavior;
import io.openepcis.eventhash.EventHashGenerator;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.context.RequestScoped;
import jakarta.enterprise.inject.Produces;
import org.eclipse.microprofile.config.inject.ConfigProperty;

import java.util.Optional;

@ApplicationScoped
public class EventHashGeneratorProducer {

    // Empty means CBVVersion.DEFAULT. Can be overridden at startup with -Dopenepcis.event-hash.cbv-version=2.1.0
    @ConfigProperty(name = "openepcis.event-hash.cbv-version")
    Optional<String> cbvVersion;

    @Produces
    @RequestScoped
    public EventHashGenerator createEventHashGenerator() {
        // Accepts 2.0, 2.1, 2.0.0 or 2.1.0; a wrong setting fails loudly instead of silently using the default
        final CBVVersion version = CbvBehavior.resolve(cbvVersion.orElse(null))
                .orElseThrow(() -> new IllegalArgumentException("Unsupported openepcis.event-hash.cbv-version '" + cbvVersion.orElse("") + "'"));
        return new EventHashGenerator(version);
    }
}
