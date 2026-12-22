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
import io.openepcis.resources.util.ResourceFinder;
import io.quarkus.test.common.http.TestHTTPEndpoint;
import io.quarkus.test.common.http.TestHTTPResource;
import io.quarkus.test.junit.QuarkusTest;
import io.quarkus.test.junit.QuarkusTestProfile;
import io.quarkus.test.junit.TestProfile;
import io.restassured.RestAssured;
import jakarta.ws.rs.core.MediaType;
import org.apache.commons.io.IOUtils;
import org.hamcrest.Matchers;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;

// The service setting openepcis.event-hash.cbv-version applies when a request has no cbvVersion
@QuarkusTest
@TestProfile(DefaultCbvVersionSettingTest.Cbv21ByDefault.class)
class DefaultCbvVersionSettingTest {

  public static class Cbv21ByDefault implements QuarkusTestProfile {
    @Override
    public Map<String, String> getConfigOverrides() {
      return Map.of("openepcis.event-hash.cbv-version", "2.1");
    }
  }

  @TestHTTPEndpoint(EventHashGeneratorResource.class)
  @TestHTTPResource
  URL url;

  @Test
  void requestWithoutCbvVersionUsesTheServiceSetting() throws IOException {
    final String body = IOUtils.toString(
        ResourceFinder.searchResource("2.0", "json", "capture/documents", null).getFirst().openStream(), StandardCharsets.UTF_8);

    for (final String accept : List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN)) {
      // no parameter: the setting (2.1) wins
      RestAssured.given().contentType(MediaType.APPLICATION_JSON).accept(accept)
          .body(body).post(url + "/generate/event-hash/document")
          .then().statusCode(200)
          .body(Matchers.containsString("?ver=CBV2.1"), Matchers.not(Matchers.containsString("?ver=CBV2.0")));
      // an explicit parameter still overrides the setting
      RestAssured.given().contentType(MediaType.APPLICATION_JSON).accept(accept)
          .queryParam("cbvVersion", "2.0").body(body).post(url + "/generate/event-hash/document")
          .then().statusCode(200)
          .body(Matchers.containsString("?ver=CBV2.0"), Matchers.not(Matchers.containsString("?ver=CBV2.1")));
    }
  }
}
