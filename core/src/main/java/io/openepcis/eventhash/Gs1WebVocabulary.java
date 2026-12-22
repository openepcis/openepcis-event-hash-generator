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
// same license header as every other file in the module
package io.openepcis.eventhash;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.openepcis.constants.EPCIS;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Property types and code values of the GS1 Web Vocabulary, read once from the bundled GS1-WebVoc-context.jsonld
 * (the context EPCIS 2.1 imports). To follow a new GS1 release, replace that file.
 */
final class Gs1WebVocabulary {
    private static final String RESOURCE = "/gs1/GS1-WebVoc-context.jsonld";

    // Properties whose value is an IRI ("@type": "@id" or "@vocab")
    private final Set<String> iriProperties;

    // Code lists of "@vocab" properties: property -> (bare code -> full URI)
    private final Map<String, Map<String, String>> codes;

    private Gs1WebVocabulary(final Set<String> iriProperties, final Map<String, Map<String, String>> codes) {
        this.iriProperties = iriProperties;
        this.codes = codes;
    }

    // Loaded on first use only, so CBV 2.0 hashing never reads the file
    private static final class Holder {
        private static final Gs1WebVocabulary INSTANCE = load();
    }

    static Gs1WebVocabulary get() {
        return Holder.INSTANCE;
    }

    // True when the context types this property's value as an IRI
    boolean isIri(final String property) {
        return iriProperties.contains(bare(property));
    }

    // The full URI of a bare code value, or the value unchanged when the property has no such code
    String code(final String property, final String value) {
        return codes.getOrDefault(bare(property), Map.of()).getOrDefault(value, value);
    }

    // "gs1:regulationType" and "regulationType" are the same term
    private static String bare(final String property) {
        return property != null && property.startsWith(EPCIS.GS1_PREFIX) ? property.substring(EPCIS.GS1_PREFIX.length()) : property;
    }

    private static Gs1WebVocabulary load() {
        try (InputStream in = Gs1WebVocabulary.class.getResourceAsStream(RESOURCE)) {
            if (in == null) {
                throw new IllegalStateException(RESOURCE + " is missing from the classpath");
            }
            final Set<String> iri = new HashSet<>();
            final Map<String, Map<String, String>> codes = new HashMap<>();
            for (final JsonNode context : new ObjectMapper().readTree(in).path("@context")) {
                context.properties().forEach(term -> {
                    final JsonNode definition = term.getValue();
                    final String type = definition.path("@type").asText();
                    if (!type.equals("@id") && !type.equals("@vocab")) {
                        return;
                    }
                    iri.add(bare(term.getKey()));
                    final Map<String, String> values = new HashMap<>();
                    definition.path("@context").properties().forEach(code -> {
                        if (code.getValue().isTextual()) {
                            values.put(code.getKey(), expand(code.getValue().asText()));
                        }
                    });
                    if (!values.isEmpty()) {
                        codes.put(bare(term.getKey()), Map.copyOf(values));
                    }
                });
            }
            return new Gs1WebVocabulary(Set.copyOf(iri), Map.copyOf(codes));
        } catch (final IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // The context writes codes as gs1:RegulationTypeCode-X
    private static String expand(final String curie) {
        return curie.startsWith(EPCIS.GS1_PREFIX) ? EPCIS.GS1_VOC_DOMAIN + curie.substring(EPCIS.GS1_PREFIX.length()) : curie;
    }
}
