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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

/**
 * Serials with every character of the GS1 set 82 hash as in the GS1 reference implementation,
 * whether captured as EPC URN, as Digital Link with the values percent-encoded (GS1 Digital Link
 * URI Syntax) or as Digital Link with the characters raw.
 */
class Set82SerialTest {

  // pre-hash of the GS1 reference implementation (epcis-event-hash-generator, Python) for the URN form
  private static final String REFERENCE = String.join("\n",
      "eventType=ObjectEvent", "eventTime=2026-01-01T00:00:00.000Z", "eventTimeZoneOffset=+00:00", "epcList",
      "epc=https://id.gs1.org/01/09521234000013/21/A!%22%25%26'()*+,-.%2F",
      "epc=https://id.gs1.org/01/09521234000013/21/B:;%3C=%3E%3F_", "action=ADD");

  private static String document(final String first, final String second) {
    return "{\"@context\":[\"https://ref.gs1.org/standards/epcis/epcis-context.jsonld\"],\"type\":\"EPCISDocument\","
        + "\"schemaVersion\":\"2.0\",\"creationDate\":\"2026-01-01T00:00:00Z\",\"epcisBody\":{\"eventList\":[{"
        + "\"type\":\"ObjectEvent\",\"eventTime\":\"2026-01-01T00:00:00Z\",\"eventTimeZoneOffset\":\"+00:00\","
        + "\"action\":\"ADD\",\"epcList\":[\"" + first.replace("\"", "\\\"") + "\",\"" + second.replace("\"", "\\\"") + "\"]}]}}";
  }

  private static String prehash(final String json) throws Exception {
    final EventHashGenerator generator = new EventHashGenerator();
    generator.prehashJoin("\n");
    final List<Map<String, String>> out = generator
        .fromJson(new ByteArrayInputStream(json.getBytes(StandardCharsets.UTF_8)), "prehash", "sha-256")
        .collect().asList().await().indefinitely();
    assertEquals(1, out.size());
    return out.get(0).get("prehash").strip();
  }

  @ParameterizedTest(name = "{0}")
  @ValueSource(strings = {
      // EPC URN, TDS escaping
      "urn:epc:id:sgtin:9521234.000001.A!%22%25%26'()*+,-.%2F|urn:epc:id:sgtin:9521234.000001.B:;%3C=%3E%3F_",
      // Digital Link, values percent-encoded as GS1 Digital Link URI Syntax requires
      "https://id.gs1.org/01/09521234000013/21/A%21%22%25%26%27%28%29%2A%2B%2C-.%2F|https://id.gs1.org/01/09521234000013/21/B%3A%3B%3C%3D%3E%3F_",
      // the same with lower-case hex
      "https://id.gs1.org/01/09521234000013/21/A%21%22%25%26%27%28%29%2a%2b%2c-.%2f|https://id.gs1.org/01/09521234000013/21/B%3a%3b%3c%3d%3e%3f_",
      // Digital Link in the reference form: TDS triplets, other characters raw
      "https://id.gs1.org/01/09521234000013/21/A!%22%25%26'()*+,-.%2F|https://id.gs1.org/01/09521234000013/21/B:;%3C=%3E%3F_",
      // a custom domain is replaced by id.gs1.org
      "https://example.com/01/09521234000013/21/A%21%22%25%26%27%28%29%2A%2B%2C-.%2F|https://example.com/01/09521234000013/21/B%3A%3B%3C%3D%3E%3F_"})
  @DisplayName("URN, encoded and raw Digital Link give the reference pre-hash")
  void everyFormGivesTheReference(final String pair) throws Exception {
    final String[] epcs = pair.split("\\|");
    assertEquals(REFERENCE, prehash(document(epcs[0], epcs[1])));
  }
}
