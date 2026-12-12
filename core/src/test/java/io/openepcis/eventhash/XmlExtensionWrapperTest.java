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

import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * The event-level {@code <extension>} of EPCIS XML adds no level to the event hash: the GS1
 * reference implementation removes the tag before hashing, and the JSON-LD form of the same
 * event carries the user extensions on the event itself.
 */
class XmlExtensionWrapperTest {

  private static final String EVENT_START =
      "<epcis:EPCISDocument xmlns:epcis=\"urn:epcglobal:epcis:xsd:2\" xmlns:example=\"http://ns.example.com/epcis\""
          + " schemaVersion=\"2.0\" creationDate=\"2020-01-01T00:00:00Z\"><EPCISBody><EventList><ObjectEvent>"
          + "<eventTime>2013-06-08T14:58:56.591Z</eventTime><eventTimeZoneOffset>+02:00</eventTimeZoneOffset>"
          + "<epcList><epc>urn:epc:id:sgtin:0614141.107346.2017</epc></epcList><action>OBSERVE</action>";
  private static final String EVENT_END = "</ObjectEvent></EventList></EPCISBody></epcis:EPCISDocument>";
  private static final String USER_EXTENSIONS =
      "<example:extension><moreExtensions><tag1>1</tag1></moreExtensions><futureExtension/></example:extension>"
          + "<example:myField>value</example:myField>";

  private static final String JSON =
      "{\"@context\":[\"https://ref.gs1.org/standards/epcis/epcis-context.jsonld\",{\"example\":\"http://ns.example.com/epcis\"}],"
          + "\"type\":\"EPCISDocument\",\"schemaVersion\":\"2.0\",\"creationDate\":\"2020-01-01T00:00:00Z\","
          + "\"epcisBody\":{\"eventList\":[{\"type\":\"ObjectEvent\",\"eventTime\":\"2013-06-08T14:58:56.591Z\","
          + "\"eventTimeZoneOffset\":\"+02:00\",\"epcList\":[\"urn:epc:id:sgtin:0614141.107346.2017\"],\"action\":\"OBSERVE\","
          + "\"example:extension\":{\"moreExtensions\":{\"tag1\":\"1\"},\"futureExtension\":\"\"},\"example:myField\":\"value\"}]}}";

  private static Map<String, String> hash(final String document, final boolean xml) throws Exception {
    final EventHashGenerator generator = new EventHashGenerator();
    generator.prehashJoin("\\n");
    final ByteArrayInputStream in = new ByteArrayInputStream(document.getBytes(StandardCharsets.UTF_8));
    final List<Map<String, String>> out =
        (xml ? generator.fromXml(in, "prehash", "sha-256") : generator.fromJson(in, "prehash", "sha-256"))
            .collect().asList().await().indefinitely();
    assertEquals(1, out.size());
    return out.get(0);
  }

  @Test
  @DisplayName("<extension> and <baseExtension> wrappers add no level, as in the JSON-LD form")
  void wrappersAddNoLevel() throws Exception {
    final Map<String, String> wrapped =
        hash(EVENT_START + "<extension>" + USER_EXTENSIONS + "</extension>" + EVENT_END, true);
    final Map<String, String> base =
        hash(EVENT_START + "<baseExtension>" + USER_EXTENSIONS + "</baseExtension>" + EVENT_END, true);
    final Map<String, String> plain = hash(EVENT_START + USER_EXTENSIONS + EVENT_END, true);
    final Map<String, String> json = hash(JSON, false);

    assertFalse(wrapped.get("prehash").contains("\nextension"), wrapped.get("prehash"));
    // an empty element inside a user extension keeps its name line, as JSON "" does
    assertTrue(wrapped.get("prehash").contains("futureExtension"), wrapped.get("prehash"));
    assertEquals(plain.get("prehash"), wrapped.get("prehash"));
    assertEquals(plain.get("prehash"), base.get("prehash"));
    assertEquals(json.get("prehash"), wrapped.get("prehash"));
    assertEquals(json.get("sha-256"), wrapped.get("sha-256"));
  }

  @Test
  @DisplayName("An <extension> inside a user extension is data and keeps its level")
  void extensionInsideAUserExtensionIsData() throws Exception {
    final String inner = "<example:a><extension>text</extension></example:a>";
    final Map<String, String> xml = hash(EVENT_START + "<extension>" + inner + "</extension>" + EVENT_END, true);
    final Map<String, String> json = hash(JSON.replace(
        "\"example:extension\":{\"moreExtensions\":{\"tag1\":\"1\"},\"futureExtension\":\"\"},\"example:myField\":\"value\"",
        "\"example:a\":{\"extension\":\"text\"}"), false);

    assertTrue(xml.get("prehash").contains("extension=text"), xml.get("prehash"));
    assertEquals(json.get("prehash"), xml.get("prehash"));
  }

  @Test
  @DisplayName("A namespace declared on the wrapper names the prefix of its children")
  void namespaceOnTheWrapper() throws Exception {
    final Map<String, String> onWrapper = hash(EVENT_START.replace(" xmlns:example=\"http://ns.example.com/epcis\"", "")
        + "<extension xmlns:example=\"http://ns.example.com/epcis\">" + USER_EXTENSIONS + "</extension>" + EVENT_END, true);
    assertEquals(hash(JSON, false).get("prehash"), onWrapper.get("prehash"));
  }

  @Test
  @DisplayName("Empty elements inside a user extension keep their name line, as in the GS1 reference")
  void emptyElementsInsideAUserExtension() throws Exception {
    final Map<String, String> xml = hash(EVENT_START + "<example:a><b>x</b><c/><d><e/></d></example:a>" + EVENT_END, true);
    final Map<String, String> json = hash(JSON.replace(
        "\"example:extension\":{\"moreExtensions\":{\"tag1\":\"1\"},\"futureExtension\":\"\"},\"example:myField\":\"value\"",
        "\"example:a\":{\"b\":\"x\",\"c\":\"\",\"d\":{\"e\":\"\"}}"), false);

    // pre-hash of the GS1 reference implementation (epcis-event-hash-generator, Python) for this event
    final String reference = String.join("\n",
        "eventType=ObjectEvent", "eventTime=2013-06-08T14:58:56.591Z", "eventTimeZoneOffset=+02:00",
        "epcList", "epc=https://id.gs1.org/01/10614141073464/21/2017", "action=OBSERVE",
        "{http://ns.example.com/epcis}a", "b=x", "c", "d", "e");
    assertEquals(reference, xml.get("prehash"));
    assertEquals(json.get("prehash"), xml.get("prehash"));
  }

  @Test
  @DisplayName("An <extension> in a user's default namespace is data, the name only matches the wrapper")
  void extensionInAUserDefaultNamespaceIsData() throws Exception {
    final Map<String, String> foreign =
        hash(EVENT_START + "<extension xmlns=\"http://ns.other.com/x\"><lot>1</lot></extension>" + EVENT_END, true);
    final Map<String, String> unwrapped = hash(EVENT_START + "<lot>1</lot>" + EVENT_END, true);
    final Map<String, String> epcisDefault = hash(EVENT_START + "<extension xmlns=\"urn:epcglobal:epcis:xsd:2\">"
        + USER_EXTENSIONS + "</extension>" + EVENT_END, true);

    assertTrue(foreign.get("prehash").contains("extension"), foreign.get("prehash"));
    assertTrue(foreign.get("prehash").contains("lot=1"), foreign.get("prehash"));
    assertFalse(foreign.get("prehash").equals(unwrapped.get("prehash")));
    // the EPCIS namespace as default is still the standard wrapper
    assertEquals(hash(JSON, false).get("prehash"), epcisDefault.get("prehash"));
  }

  @Test
  @DisplayName("A default namespace ends with its element: a later <extension> is a wrapper again")
  void defaultNamespaceScopeEnds() throws Exception {
    final Map<String, String> xml = hash(EVENT_START + "<x xmlns=\"http://ns.other.com/x\"><y>1</y></x>"
        + "<extension>" + USER_EXTENSIONS + "</extension>" + EVENT_END, true);
    assertFalse(xml.get("prehash").contains("\nextension"), xml.get("prehash"));
    assertTrue(xml.get("prehash").contains("futureExtension"), xml.get("prehash"));
  }
}
