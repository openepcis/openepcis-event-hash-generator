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
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * EPC pure identity URIs of TDS schemes without a GS1 Digital Link (CBV 2.0 section 8.1.1 allows
 * them) enter the hash as captured, as in the GS1 reference implementation. Other URN forms stay
 * refused.
 */
class TdsEpcWithoutDigitalLinkTest {

  private static String document(final String epcs, final String parent) {
    return "{\"@context\":[\"https://ref.gs1.org/standards/epcis/epcis-context.jsonld\"],\"type\":\"EPCISDocument\","
        + "\"schemaVersion\":\"2.0\",\"creationDate\":\"2026-01-01T00:00:00Z\",\"epcisBody\":{\"eventList\":[{"
        + "\"type\":\"ObjectEvent\",\"eventTime\":\"2026-01-01T00:00:00Z\",\"eventTimeZoneOffset\":\"+00:00\","
        + "\"action\":\"ADD\",\"epcList\":[" + epcs + "]" + (parent == null ? "" : ",\"parentID\":\"" + parent + "\"")
        + "}]}}";
  }

  private static Map<String, String> hash(final String json) throws Exception {
    final EventHashGenerator generator = new EventHashGenerator();
    generator.prehashJoin("\n");
    final List<Map<String, String>> out = generator
        .fromJson(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "prehash", "sha-256")
        .collect().asList().await().indefinitely();
    assertEquals(1, out.size());
    return out.get(0);
  }

  @Test
  @DisplayName("GID, USDOD, ADI, BIC and IMOVN hash as captured, like the GS1 reference")
  void matchesTheReference() throws Exception {
    final Map<String, String> h = hash(document(
        "\"urn:epc:id:gid:95100000.12345.1\",\"urn:epc:id:usdod:2S194.12345678901\",\"urn:epc:id:adi:2S194.1234567.SER\","
            + "\"urn:epc:id:bic:CSQU3054383\",\"urn:epc:id:imovn:9176187\",\"urn:epc:id:sgtin:9521234.000001.X1\"",
        "urn:epc:id:gid:95100000.12345.2"));
    // pre-hash of the GS1 reference implementation (epcis-event-hash-generator, Python) for this event
    final String reference = String.join("\n",
        "eventType=ObjectEvent", "eventTime=2026-01-01T00:00:00.000Z", "eventTimeZoneOffset=+00:00", "epcList",
        "epc=https://id.gs1.org/01/09521234000013/21/X1", "epc=urn:epc:id:adi:2S194.1234567.SER",
        "epc=urn:epc:id:bic:CSQU3054383", "epc=urn:epc:id:gid:95100000.12345.1", "epc=urn:epc:id:imovn:9176187",
        "epc=urn:epc:id:usdod:2S194.12345678901", "parentID=urn:epc:id:gid:95100000.12345.2", "action=ADD");
    assertEquals(reference, h.get("prehash").strip());
  }

  @ParameterizedTest
  @ValueSource(strings = {"urn:epc:id:unknown:9521234.1", "urn:epc:id:gidx:1.2.3"})
  @DisplayName("Unknown EPC URN schemes are still refused")
  void otherFormsAreRefused(final String urn) {
    assertThrows(Exception.class, () -> hash(document("\"" + urn + "\"", null)));
  }
}
