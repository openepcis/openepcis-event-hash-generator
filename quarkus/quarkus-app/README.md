[![License](https://img.shields.io/badge/License-Apache_2.0-blue.svg)](../../LICENSE)

# openepcis-event-hash-generator-service

This Quarkus application is the REST service of the [OpenEPCIS Event Hash Generator](https://github.com/openepcis/openepcis-event-hash-generator). You send an EPCIS document (JSON/JSON-LD or XML) and it returns one hash ID per event, so duplicate events can be detected.

The service listens on port 9000. You can try it in the browser with the Swagger UI at `http://localhost:9000/q/swagger-ui/`, or use the hosted version at [tools.openepcis.io](https://tools.openepcis.io/q/swagger-ui/).

### Endpoints

| Endpoint | Request body |
|---|---|
| `POST /api/generate/event-hash/document` | A complete EPCIS document |
| `POST /api/generate/event-hash/events` | A JSON array of events, or one XML event |

Send the body as `application/json`, `application/xml` or `text/xml`. The answer is JSON by default, or one hash per line with `Accept: text/plain`.

### Parameters

All query parameters are optional.

| Parameter | Default | Meaning |
|---|---|---|
| `hashAlgorithm` | `sha-256` | One of sha-1, sha-224, sha-256, sha-384, sha-512, sha3-224, sha3-256, sha3-384, sha3-512, md2, md5. |
| `prehash` | `false` | If `true`, each result also contains the pre-hash string the hash was built from (useful to find why two hashes differ). |
| `beautifyPreHash` | `false` | If `true`, the pre-hash string gets a line break between fields, for easier reading. Only used together with `prehash=true`. |
| `cbvVersion` | service setting | `2.0` or `2.1` (also `2.0.0`, `2.1.0`). Selects the CBV hash rules and the `?ver=CBV2.x` suffix of the hash ID. Any other value gives HTTP 400. |

Example:

```bash
curl -X POST "http://localhost:9000/api/generate/event-hash/document?cbvVersion=2.1" \
  -H "Content-Type: application/json" \
  --data-binary @epcis-document.json
```

### Configuration

| Setting | Default | Meaning |
|---|---|---|
| `openepcis.event-hash.cbv-version` | `2.0.0` | CBV version used when a request has no `cbvVersion`. Can be set as a `-D` flag, in `application.yml`, or as the environment variable `OPENEPCIS_EVENT_HASH_CBV_VERSION`. |
| `openepcis.eventhash.maxPendingEvents` | `4096` | How many events may wait for a slow consumer. Above that the request fails instead of running out of memory. This one is a JVM system property only (`-D`); an environment variable is not read. |

Example with CBV 2.1 as the default and a larger buffer:

```bash
java \
  -Dopenepcis.event-hash.cbv-version=2.1 \
  -Dopenepcis.eventhash.maxPendingEvents=16384 \
  -jar openepcis-event-hash-generator-service-runner.jar
```

In Docker, pass the CBV version with `-e OPENEPCIS_EVENT_HASH_CBV_VERSION=2.1` and the buffer size with `-e JAVA_TOOL_OPTIONS=-Dopenepcis.eventhash.maxPendingEvents=16384`.

### Health and metrics

| Endpoint | Purpose |
|---|---|
| `GET /q/health/ready` | Readiness, for a Kubernetes `readinessProbe` or a Docker `HEALTHCHECK` |
| `GET /q/health/live` | Liveness, for a Kubernetes `livenessProbe` |
| `GET /q/health` | Both checks together |
| `GET /q/metrics` | Prometheus metrics (HTTP requests, JVM memory, GC, threads) |

The readiness check hashes a fixed test value and compares it with the known result. If they differ (for example a broken native image), it reports `DOWN` and shows the `expected` and `actual` values.

```bash
curl -s http://localhost:9000/q/health/ready
```

```json
{
  "status": "UP",
  "checks": [
    {
      "name": "OpenEPCIS Event Hash Generator health check",
      "status": "UP",
      "data": { "smokeTest": "PASS" }
    }
  ]
}
```

Kubernetes probes:

```yaml
readinessProbe:
  httpGet: { path: /q/health/ready, port: 9000 }
  initialDelaySeconds: 5
  periodSeconds: 10
livenessProbe:
  httpGet: { path: /q/health/live, port: 9000 }
  initialDelaySeconds: 15
  periodSeconds: 30
```

### Using the Swagger UI

1. Open the Swagger UI and expand one of the endpoints.
2. Click "Try it out".
3. Set the parameters you need, choose JSON or XML as the content type, and paste your EPCIS document.
4. Click "Execute". You get the list of hash IDs, or an error message that explains what is wrong with the document.

![Generating hash IDs in the Swagger UI](readme-rest-swaggerui.gif)

### References

- [OpenEPCIS Event Hash Generator](https://github.com/openepcis/openepcis-event-hash-generator): the library, the command line tool and this service.
- [EPCIS Event Hash Generator by Ralph Tröger](https://github.com/RalphTro/epcis-event-hash-generator): the algorithm, the canonical order of fields and the reference implementation.
