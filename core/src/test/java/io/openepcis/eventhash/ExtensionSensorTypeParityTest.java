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
import static org.junit.jupiter.api.Assertions.assertTrue;

import io.openepcis.constants.CBVVersion;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

/**
 * A sensorReport typed with an extension vocabulary (here the OpenEPCIS battery vocabulary) and
 * a small decimal value must give the same Event Hash ID whether it arrives as JSON-LD (CURIE +
 * plain decimal), as XML with the prefix declared (CURIE + exponent notation as JAXB prints a
 * Double) or as XML with the full IRI. CBV 2.0 section 8.9.2: the hash is independent of the
 * data binding; rule 6: no trailing zeros.
 */
class ExtensionSensorTypeParityTest {

    private static final String NS = "https://ref.openepcis.org/extensions/eu/battery/";

    private static final String JSON = """
        {
          "@context": ["https://ref.gs1.org/standards/epcis/2.0.0/epcis-context.jsonld", {"eubat": "%s"}],
          "type": "EPCISDocument", "schemaVersion": "2.0", "creationDate": "2026-12-01T09:00:00.000Z",
          "epcisBody": {"eventList": [{
            "type": "ObjectEvent",
            "eventTime": "2024-11-12T05:00:00.000Z", "eventTimeZoneOffset": "+01:00",
            "epcList": ["https://id.gs1.org/01/09521104200017/21/CT24-0386-00001"],
            "action": "OBSERVE", "bizStep": "inspecting",
            "sensorElementList": [{
              "sensorMetadata": {"time": "2024-11-12T05:00:00.000Z"},
              "sensorReport": [
                {"type": "eubat:InitialCellInternalResistance", "value": 0.000212, "uom": "OHM"},
                {"type": "eubat:InitialCapacity", "value": 201.9, "uom": "AMH"},
                {"type": "Voltage", "value": 3.29, "uom": "VLT"}
              ]
            }]
          }]}
        }""".formatted(NS);

    private static final String XML_TEMPLATE = """
        <?xml version="1.0" encoding="UTF-8"?>
        <epcis:EPCISDocument xmlns:epcis="urn:epcglobal:epcis:xsd:2" xmlns:gs1="https://gs1.org/voc/"
            xmlns:eubat="%s" schemaVersion="2.0" creationDate="2026-12-01T09:00:00.000Z">
          <EPCISBody><EventList><ObjectEvent>
            <eventTime>2024-11-12T05:00:00.000Z</eventTime>
            <eventTimeZoneOffset>+01:00</eventTimeZoneOffset>
            <epcList><epc>https://id.gs1.org/01/09521104200017/21/CT24-0386-00001</epc></epcList>
            <action>OBSERVE</action>
            <bizStep>urn:epcglobal:cbv:bizstep:inspecting</bizStep>
            <sensorElementList><sensorElement>
              <sensorMetadata time="2024-11-12T05:00:00.000Z"/>
              <sensorReport type="%s" value="2.12E-4" uom="OHM"/>
              <sensorReport type="%s" value="201.90" uom="AMH"/>
              <sensorReport type="gs1:Voltage" value="3.290" uom="VLT"/>
            </sensorElement></sensorElementList>
          </ObjectEvent></EventList></EPCISBody>
        </epcis:EPCISDocument>""";

    private static final String XML_CURIE = XML_TEMPLATE.formatted(NS, "eubat:InitialCellInternalResistance", "eubat:InitialCapacity");
    private static final String XML_IRI = XML_TEMPLATE.formatted(NS, NS + "InitialCellInternalResistance", NS + "InitialCapacity");

    private static Map<String, String> hash(final String doc, final boolean xml, final CBVVersion version) throws java.io.IOException {
        final EventHashGenerator generator = new EventHashGenerator(version);
        generator.prehashJoin("\\n");
        final ByteArrayInputStream in = new ByteArrayInputStream(doc.getBytes(StandardCharsets.UTF_8));
        final List<Map<String, String>> out =
            (xml ? generator.fromXml(in, "prehash", "sha-256") : generator.fromJson(in, "prehash", "sha-256"))
                .collect().asList().await().indefinitely();
        assertEquals(1, out.size());
        return out.get(0);
    }

    @ParameterizedTest(name = "CBV {0}")
    @EnumSource(value = CBVVersion.class, names = {"VERSION_2_0_0", "VERSION_2_1_0"})
    @DisplayName("Extension sensor types and exponent decimals hash the same in JSON-LD and XML")
    void sameHashAcrossBindings(final CBVVersion version) throws java.io.IOException {
        final Map<String, String> json = hash(JSON, false, version);
        final Map<String, String> xmlCurie = hash(XML_CURIE, true, version);
        final Map<String, String> xmlIri = hash(XML_IRI, true, version);

        final String prehash = json.get("prehash");
        assertTrue(prehash.contains("type=" + NS + "InitialCellInternalResistance"), prehash);
        assertTrue(prehash.contains("value=0.000212"), prehash);
        assertFalse(prehash.contains("eubat:"), prehash);

        assertEquals(json.get("prehash"), xmlCurie.get("prehash"), "JSON-LD vs XML (CURIE)");
        assertEquals(json.get("sha-256"), xmlCurie.get("sha-256"), "JSON-LD vs XML (CURIE)");
        assertEquals(json.get("prehash"), xmlIri.get("prehash"), "JSON-LD vs XML (full IRI)");
        assertEquals(json.get("sha-256"), xmlIri.get("sha-256"), "JSON-LD vs XML (full IRI)");
    }
}
