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
package io.openepcis.eventhash.generator.resource.test;

import io.openepcis.eventhash.generator.resource.EventHashGeneratorResource;
import io.openepcis.eventhash.generator.test.AbstractEventHashGeneratorTest;
import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.openepcis.resources.util.ResourceFinder;
import io.restassured.RestAssured;
import jakarta.ws.rs.core.MediaType;
import java.io.IOException;
import org.apache.commons.io.IOUtils;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.net.URL;

@QuarkusTest
public class EventHashGeneratorResourceTest extends AbstractEventHashGeneratorTest {

  @TestHTTPEndpoint(EventHashGeneratorResource.class)
  @TestHTTPResource
  URL url;

  @Override
  protected String documentApi() {
    return url + "/generate/event-hash/document";
  }

  @Override
  protected String eventsApi() {
    return url + "/generate/event-hash/events";
  }

  @Test
  public void cbvVersionAliasesSelectTheRequestedVersion() throws IOException {
    final String body = IOUtils.toString(
        ResourceFinder.searchResource("2.0", "json", "capture/documents", null).getFirst().openStream(), StandardCharsets.UTF_8);
    // Short, full and CBV-prefixed forms all select the requested version, on the JSON and the text endpoint
    final Map<String, String> expected = Map.of(
        "2.0", "?ver=CBV2.0", "2.0.0", "?ver=CBV2.0", "CBV2.0", "?ver=CBV2.0",
        "2.1", "?ver=CBV2.1", "2.1.0", "?ver=CBV2.1", "CBV2.1", "?ver=CBV2.1");
    for (final String accept : List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN)) {
      expected.forEach((version, suffix) -> {
        final String other = suffix.endsWith("2.0") ? "?ver=CBV2.1" : "?ver=CBV2.0";
        RestAssured.given().contentType(MediaType.APPLICATION_JSON).accept(accept)
            .queryParam("cbvVersion", version).body(body).post(documentApi())
            .then().statusCode(200)
            .body(Matchers.containsString(suffix), Matchers.not(Matchers.containsString(other)));
      });
      // No parameter keeps the CBV 2.0 default
      RestAssured.given().contentType(MediaType.APPLICATION_JSON).accept(accept)
          .body(body).post(documentApi())
          .then().statusCode(200).body(Matchers.containsString("?ver=CBV2.0"));
      // Unsupported values are rejected before any hashing starts
      RestAssured.given().contentType(MediaType.APPLICATION_JSON).accept(accept)
          .queryParam("cbvVersion", "9.9").body(body).post(documentApi())
          .then().statusCode(400);
    }
  }
}
