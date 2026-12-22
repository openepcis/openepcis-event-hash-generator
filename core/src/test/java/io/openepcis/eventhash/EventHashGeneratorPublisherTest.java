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

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import io.openepcis.constants.CBVVersion;
import io.smallrye.mutiny.Multi;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

class EventHashGeneratorPublisherTest {

    private EventHashGenerator eventHashGenerator;
    private EventHashGenerator eventHashGenerator21;

    @BeforeEach
    void before() {
        eventHashGenerator = new EventHashGenerator();
        eventHashGenerator21 = new EventHashGenerator(CBVVersion.VERSION_2_1_0);
        eventHashGenerator.prehashJoin("\\n");
        eventHashGenerator21.prehashJoin("\\n");
    }

    // General test to fix bugs or necessary code modification for XML document.
    @Test
    void xmlHashGeneratorTest() {
        final InputStream xmlStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/XML/Capture/Documents/ObjectEvent.xml");
        final Multi<Map<String, String>> xmlHashIds = eventHashGenerator.fromXml(xmlStream, "prehash", "sha-256");
        assertEquals(2, xmlHashIds.subscribe().asStream().toList().size());
    }

    // General test to fix bugs or necessary code modification for JSON document. Use non-default algorithm
    @Test
    void jsonHashGeneratorTest() throws IOException {
        final InputStream jsonStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/JSON/Capture/Documents/ObjectEvent.json");
        final Multi<Map<String, String>> jsonHashIds = eventHashGenerator.fromJson(jsonStream, "prehash", "sha3-256");
        assertEquals(2, jsonHashIds.subscribe().asStream().toList().size());
    }

    // Test to ensure invalid input data throws exception
    @Test
    void withInvalidInputData() throws IOException {
        final InputStream xmlStream = new ByteArrayInputStream("bogus-data".getBytes(StandardCharsets.UTF_8));
        final InputStream jsonStream = new ByteArrayInputStream("bogus-data".getBytes(StandardCharsets.UTF_8));

        final Stream<String> xmlHashes = eventHashGenerator.fromXml(xmlStream, "sha-512").subscribe().asStream();
        final Stream<String> jsonHashes = eventHashGenerator.fromJson(jsonStream, "sha-512").subscribe().asStream();

        assertThrows(RuntimeException.class, xmlHashes::toList);
        assertThrows(RuntimeException.class, jsonHashes::toList);
    }

    @Test
    void subMilliTimestampRoundsAndStaysInParity() throws IOException {
        // eventTime has a 4th decimal (…03.1415Z); rule 9 rounds the 3rd decimal up -> .142Z.
        final InputStream xmlStream = getClass().getResourceAsStream("/xml/SubMilliTimeStamp.xml");
        final InputStream jsonStream = getClass().getResourceAsStream("/json/SubMilliTimeStamp.json");

        final Map<String, String> xmlOut = eventHashGenerator21.fromXml(xmlStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();
        final Map<String, String> jsonOut = eventHashGenerator21.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();

        assertTrue(xmlOut.get("prehash").contains("eventTime=2023-01-18T11:04:03.142Z"), "sub-ms should round up: " + xmlOut.get("prehash"));
        assertTrue(jsonOut.get("prehash").contains("eventTime=2023-01-18T11:04:03.142Z"), "sub-ms should round up: " + jsonOut.get("prehash"));
        assertEquals(xmlOut.get("prehash"), jsonOut.get("prehash"));
        assertEquals(xmlOut.get("sha-256"), jsonOut.get("sha-256"));
    }

    @Test
    void sensorReportGs1CurieExpandsToVocUri() throws IOException {
        final InputStream jsonStream = getClass().getResourceAsStream("/json/SensorReportGs1Curie.json");
        final Map<String, String> jsonOut = eventHashGenerator21.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();
        // rule 15: gs1:Temperature -> https://ref.gs1.org/voc/Temperature (expanded, not stripped to bare)
        assertTrue(jsonOut.get("prehash").contains("type=https://ref.gs1.org/voc/Temperature"), "gs1: CURIE should expand: " + jsonOut.get("prehash"));
    }

    @Test
    void epcListNormalization() throws IOException {
        final InputStream jsonStream = getClass().getResourceAsStream("/json/epclist_normalisation.jsonld");
        final Map<String, String> jsonOut = eventHashGenerator.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();

        // rule 16: epcList should be normalized to a single string with comma-separated EPCs
        assertTrue(jsonOut.get("prehash").contains("epc=https://id.gs1.org/8010/061414111111111111111-A%23%2F/8011/1234"), "CPI identifier should be normalized");
        assertTrue(jsonOut.get("prehash").contains("epc=https://id.gs1.org/01/80614141123458/21/6789%2F%26%25%22!%3F()"), "SGTIN identifier should be normalized");
    }

    @Test
    void epcListOrder() throws IOException {
        final InputStream xmlStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/XML/Capture/Documents/epcisDocWithAllGS1Keys.xml");
        final InputStream jsonStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/JSON/Capture/Documents/epcisDocWithAllGS1Keys.json");

        final Map<String, String> xmlOut = eventHashGenerator.fromXml(xmlStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();
        final Map<String, String> jsonOut = eventHashGenerator.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();

        assertEquals("ni:///sha-256;40744f32beff53a4bf5bb5956d465cb52de5bbcc9f131409d8efb903b04d9351?ver=CBV2.0", jsonOut.get("sha-256"));
        assertEquals(xmlOut.get("sha-256"), jsonOut.get("sha-256"));
    }

    // An empty extension element (<rail:vehicleMasterGIAI/>) and JSON "" keep the same name line, CBV 2.0 and 2.1
    @Test
    void emptyExtensionElementHashesLikeEmptyString() throws IOException {
        for (final EventHashGenerator generator : List.of(eventHashGenerator, eventHashGenerator21)) {
            final InputStream xmlStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/XML/Capture/Events/TransactionEvent.xml");
            final InputStream jsonStream = getClass().getClassLoader().getResourceAsStream("2.0/EPCIS/JSON/Capture/Events/TransactionEvent.json");
            final Map<String, String> xml = generator.fromXml(xmlStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();
            final Map<String, String> json = generator.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();

            assertTrue(xml.get("prehash").contains("{urn:gs1:epcisapp:rail:}vehicleMasterGIAI\n"), xml.get("prehash"));
            assertEquals(json.get("prehash"), xml.get("prehash"));
            assertEquals(json.get("sha-256"), xml.get("sha-256"));
        }
    }

    @Test
    void defaultAndUnknownVersionsBothStampCbv2_0() throws IOException {
        // no-arg default, explicit null, and an UNREGISTERED version must all stamp ?ver=CBV2.0
        for (final EventHashGenerator g : List.of(new EventHashGenerator(), new EventHashGenerator(CBVVersion.VERSION_1_2_2))) {
            final InputStream jsonStream = getClass().getResourceAsStream("/json/DefaultVersionStamp.json");
            final Map<String, String> jsonHash = g.fromJson(jsonStream, "prehash", "sha-256").subscribe().asStream().toList().getFirst();
            final String hash = jsonHash.get("sha-256");
            assertTrue(hash.endsWith("?ver=CBV2.0"), "expected CBV2.0 suffix, got: " + hash);
        }
    }

    @Test
    void hugeExponentInIlmdIsHashedAsTextInBothFormats() {
        // ILMD lot code "1E999999999" looks like a number with a billion zeros; it must stay text and never be expanded
        for (final EventHashGenerator generator : List.of(eventHashGenerator, eventHashGenerator21)) {
            final Map<String, String> xmlOut = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> firstEvent(generator, "/xml/HugeExponentIlmd.xml", true));
            final Map<String, String> jsonOut = assertTimeoutPreemptively(Duration.ofSeconds(10), () -> firstEvent(generator, "/json/HugeExponentIlmd.json", false));

            assertTrue(xmlOut.get("prehash").contains("{https://ns.example.com/ex/}lotCode=1E999999999"), xmlOut.get("prehash"));
            assertEquals(xmlOut.get("prehash"), jsonOut.get("prehash"), xmlOut.get("sha-256"));
            assertEquals(xmlOut.get("sha-256"), jsonOut.get("sha-256"));
        }
    }

    @Test
    void extensionSensorTypeBatteryHashesAlikeInXmlAndJson() throws IOException {
        // A battery event: XML writes 2.12E-4 and 201.90, JSON writes 0.000212 and 201.9; both must give one hash
        for (final EventHashGenerator generator : List.of(eventHashGenerator, eventHashGenerator21)) {
            final Map<String, String> xmlOut = firstEvent(generator, "/xml/ExtensionSensorTypeBattery.xml", true);
            final Map<String, String> jsonOut = firstEvent(generator, "/json/ExtensionSensorTypeBattery.json", false);
            final Map<String, String> xmlIriOut = firstEvent(generator, "/xml/ExtensionSensorTypeBatteryIri.xml", true);
            final String prehash = xmlOut.get("prehash");

            assertTrue(prehash.contains("value=0.000212"), prehash);
            assertTrue(prehash.contains("value=201.9"), prehash);
            assertFalse(prehash.contains("E-4"), prehash);
            assertTrue(prehash.contains("{https://ns.example.com/ex/}lotCode=1E5"), prehash);
            assertFalse(prehash.contains("lotCode=100000"), prehash);
            assertEquals(prehash, jsonOut.get("prehash"), xmlOut.get("sha-256"));
            assertEquals(xmlOut.get("sha-256"), jsonOut.get("sha-256"));

            if (xmlOut.get("sha-256").endsWith("?ver=CBV2.1")) {
                // CBV 2.1 rule 15: the CURIE is expanded, so the full-IRI XML hashes the same
                assertTrue(prehash.contains("type=https://ref.openepcis.org/extensions/eu/battery/InitialCapacity"), prehash);
                assertEquals(prehash, xmlIriOut.get("prehash"));
                assertEquals(xmlOut.get("sha-256"), xmlIriOut.get("sha-256"));
            } else {
                // CBV 2.0 has no CURIE rule, so the CURIE stays as written
                assertTrue(prehash.contains("type=eubat:InitialCapacity"), prehash);
                assertNotEquals(xmlOut.get("sha-256"), xmlIriOut.get("sha-256"));
            }
        }
    }

    @Test
    void cbvVersionInputResolves() {
        // Short, full and CBV-prefixed forms map to the registered version; blank and null give the 2.0 default
        for (final String in : List.of("2.0", "2.0.0", "2.0.1", "CBV2.0", "cbv 2.0", " 2.0 ", "")) {
            assertEquals(Optional.of(CBVVersion.VERSION_2_0_0), CbvBehavior.resolve(in), in);
        }
        assertEquals(Optional.of(CBVVersion.VERSION_2_0_0), CbvBehavior.resolve(null));
        for (final String in : List.of("2.1", "2.1.0", "CBV2.1", "cbv2.1.0")) {
            assertEquals(Optional.of(CBVVersion.VERSION_2_1_0), CbvBehavior.resolve(in), in);
        }
        // Unsupported versions and junk are rejected instead of silently becoming 2.0
        for (final String in : List.of("2.2", "1.2.2", "2", "abc", "2.1.x", "3.0")) {
            assertTrue(CbvBehavior.resolve(in).isEmpty(), in);
        }
    }

    @Test
    void curieInIriFieldsIsExpandedOnlyForCbv21() throws IOException {
        // CBV 2.1 rule 15 expands a declared CURIE in every IRI field; undeclared prefixes and text values stay; CBV 2.0 expands nothing new
        final String xml = "/2.0/EPCIS/XML/Capture/Documents/CurieInIriFields.xml";
        final String json = "/2.0/EPCIS/JSON/Capture/Documents/CurieInIriFields.json";
        final Map<String, String> xml21 = firstEvent(eventHashGenerator21, xml, true);
        final Map<String, String> json21 = firstEvent(eventHashGenerator21, json, false);
        final String prehash = xml21.get("prehash");

        assertTrue(prehash.contains("bizStep=https://ns.example.com/epcis/checking"), prehash);
        assertTrue(prehash.contains("type=https://ref.gs1.org/cbv/my_own_party"), prehash);
        assertTrue(prehash.contains("id=https://ns.example.com/epcis/dock1"), prehash);
        assertTrue(prehash.contains("bizTransaction=https://ns.example.com/epcis/po1"), prehash);
        assertTrue(prehash.contains("source=https://ns.example.com/epcis/party1"), prehash);
        assertTrue(prehash.contains("deviceID=https://ns.example.com/epcis/dev1"), prehash);
        assertTrue(prehash.contains("id=geo:42.698334,23.319941"), prehash);
        assertTrue(prehash.contains("{https://ns.example.com/epcis/}status=gs1:Active"), prehash);
        assertEquals(xml21.get("prehash"), json21.get("prehash"));
        assertEquals(xml21.get("sha-256"), json21.get("sha-256"));

        final Map<String, String> xml20 = firstEvent(eventHashGenerator, xml, true);
        final Map<String, String> json20 = firstEvent(eventHashGenerator, json, false);
        assertTrue(xml20.get("prehash").contains("bizStep=example:checking"), xml20.get("prehash"));
        assertTrue(xml20.get("prehash").contains("source=example:party1"), xml20.get("prehash"));
        assertEquals(xml20.get("sha-256"), json20.get("sha-256"));
    }

    @Test
    void masterDataAvailableForFollowsCbv21Step25() throws IOException {
        // CBV 2.1 step 25 example confirmed by GS1: names stay bare, GS1 code values become full URIs
        final String resource = "/2.1/EPCIS/JSON/Capture/Documents/ObjectEvent_with_masterDataAvailableFor_cbv21_example.json";
        final Map<String, String> v21 = firstEvent(eventHashGenerator21, resource, false);
        assertEquals("ni:///sha-256;8ce718bf694eb378d31981d2f3fb318c5d7aefc473cf02900ffa27c995b7fb85?ver=CBV2.1", v21.get("sha-256"), v21.get("prehash"));

        // @id instead of id, and the code written as a gs1: CURIE or as its full URI, give the same hash
        final ObjectNode event = (ObjectNode) new ObjectMapper().readTree(getClass().getResourceAsStream(resource)).at("/epcisBody/eventList/0");
        final ObjectNode block = (ObjectNode) event.at("/masterDataAvailableFor/0");
        final ObjectNode regulation = (ObjectNode) block.at("/regulatoryInformation/0");
        block.set("@id", block.remove("id"));
        regulation.put("regulationType", "gs1:RegulationTypeCode-DEFORESTATION_REGULATION");
        assertEquals(v21.get("sha-256"), eventHashGenerator21.fromObjectNode(event, "prehash", "sha-256").subscribe().asStream().toList().getFirst().get("sha-256"));
        regulation.put("regulationType", "https://ref.gs1.org/voc/RegulationTypeCode-DEFORESTATION_REGULATION");
        assertEquals(v21.get("sha-256"), eventHashGenerator21.fromObjectNode(event, "prehash", "sha-256").subscribe().asStream().toList().getFirst().get("sha-256"));

        // CBV 2.0 has no step 25: the code value stays as written
        assertTrue(firstEvent(eventHashGenerator, resource, false).get("prehash").contains("regulationType=DEFORESTATION_REGULATION"));
    }

    @Test
    void masterDataAvailableForGs1NamesHashBare() throws IOException {
        // gs1:x, https://ref.gs1.org/voc/x and bare x are one GS1 Web Vocabulary term, so CBV 2.1 hashes all three like the bare example
        final String resource = "/2.1/EPCIS/JSON/Capture/Documents/ObjectEvent_with_masterDataAvailableFor_cbv21_example.json";
        final String expected = firstEvent(eventHashGenerator21, resource, false).get("sha-256");

        final ObjectNode event = (ObjectNode) new ObjectMapper().readTree(getClass().getResourceAsStream(resource)).at("/epcisBody/eventList/0");
        event.set("gs1:masterDataAvailableFor", event.remove("masterDataAvailableFor"));
        final ObjectNode regulation = (ObjectNode) event.at("/gs1:masterDataAvailableFor/0/regulatoryInformation/0");
        regulation.set("gs1:regulationType", regulation.remove("regulationType"));
        regulation.set("https://ref.gs1.org/voc/regulatoryAct", regulation.remove("regulatoryAct"));

        assertEquals(expected, eventHashGenerator21.fromObjectNode(event, "prehash", "sha-256").subscribe().asStream().toList().getFirst().get("sha-256"));
    }

    // Hashes a test resource and returns its only event (pre-hash string plus sha-256)
    private Map<String, String> firstEvent(final EventHashGenerator generator, final String resource, final boolean xml) throws IOException {
        final InputStream stream = getClass().getResourceAsStream(resource);
        final Multi<Map<String, String>> out = xml ? generator.fromXml(stream, "prehash", "sha-256") : generator.fromJson(stream, "prehash", "sha-256");
        final List<Map<String, String>> events = out.subscribe().asStream().toList();
        assertEquals(1, events.size(), resource);
        return events.getFirst();
    }
}
