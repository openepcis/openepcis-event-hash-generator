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
package io.openepcis.eventhash;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.openepcis.constants.CBVVersion;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A sensorReport typed with an extension vocabulary (here the OpenEPCIS battery vocabulary) and
 * a small decimal value must give the same Event Hash ID whether it arrives as JSON-LD (CURIE +
 * plain decimal) or as XML with the prefix declared (CURIE + exponent notation as JAXB prints a
 * Double). CBV 2.1 rule 15 also expands the CURIE, so XML with the full IRI hashes the same too.
 * CBV 2.0 section 8.9.2: the hash is independent of the data binding; rule 6: no trailing zeros.
 */
class ExtensionSensorTypeParityTest {

    private static final String NS = "https://ref.openepcis.org/extensions/eu/battery/";

    private static final String JSON = "/json/ExtensionSensorTypeBattery.json";
    private static final String XML_CURIE = "/xml/ExtensionSensorTypeBattery.xml";
    private static final String XML_IRI = "/xml/ExtensionSensorTypeBatteryIri.xml";

    private static Map<String, String> hash(final String resource, final boolean xml, final CBVVersion version) throws IOException {
        final EventHashGenerator generator = new EventHashGenerator(version);
        generator.prehashJoin("\\n");
        final InputStream in = ExtensionSensorTypeParityTest.class.getResourceAsStream(resource);
        final List<Map<String, String>> out =
            (xml ? generator.fromXml(in, "prehash", "sha-256") : generator.fromJson(in, "prehash", "sha-256"))
                .collect().asList().await().indefinitely();
        assertEquals(1, out.size());
        return out.get(0);
    }

    @ParameterizedTest(name = "CBV {0}")
    @EnumSource(value = CBVVersion.class, names = {"VERSION_2_0_0", "VERSION_2_1_0"})
    @DisplayName("Extension sensor types and exponent decimals hash the same in JSON-LD and XML")
    void sameHashAcrossBindings(final CBVVersion version) throws IOException {
        final Map<String, String> json = hash(JSON, false, version);
        final Map<String, String> xmlCurie = hash(XML_CURIE, true, version);
        final Map<String, String> xmlIri = hash(XML_IRI, true, version);

        final String prehash = json.get("prehash");
        assertTrue(prehash.contains("value=0.000212"), prehash);
        assertTrue(prehash.contains("value=201.9"), prehash);
        // Exponent form is converted only in standard sensor fields; ILMD text like 1E5 stays as written
        assertTrue(prehash.contains("{https://ns.example.com/ex/}lotCode=1E5"), prehash);
        assertFalse(prehash.contains("lotCode=100000"), prehash);

        assertEquals(json.get("prehash"), xmlCurie.get("prehash"), "JSON-LD vs XML (CURIE)");
        assertEquals(json.get("sha-256"), xmlCurie.get("sha-256"), "JSON-LD vs XML (CURIE)");

        if (CbvBehavior.of(version).expandAllCuries()) {
            // CBV 2.1 rule 15: the CURIE is expanded, so the full-IRI XML hashes the same too
            assertTrue(prehash.contains("type=" + NS + "InitialCellInternalResistance"), prehash);
            assertFalse(prehash.contains("eubat:"), prehash);
            assertEquals(json.get("prehash"), xmlIri.get("prehash"), "JSON-LD vs XML (full IRI)");
            assertEquals(json.get("sha-256"), xmlIri.get("sha-256"), "JSON-LD vs XML (full IRI)");
        } else {
            // CBV 2.0 has no CURIE expansion rule, so the CURIE stays as written
            assertTrue(prehash.contains("type=eubat:InitialCellInternalResistance"), prehash);
            assertNotEquals(json.get("sha-256"), xmlIri.get("sha-256"), "CBV 2.0 keeps the CURIE");
        }
    }
}
