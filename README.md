# Legal matter export with a signed download

Run the example from the repository root:

```bash
export INFRAI_API_KEY=your-key
export INFRAI_BUCKET=your-unique-bucket
javac -d out $(find src -name '*.java')
java -cp out com.example.legalexport.ExportExample
java -cp out com.example.legalexport.MatterExportServiceTest
```

The example models one intake record, delivery of a signed document, and a deadline follow-up decision. It writes a CSV object and returns a short-lived download URL. The same export is also rendered as a PDF through Infrai. Both calls use the same `INFRAI_API_KEY` and the same `https://api.infrai.cc/v1` base URL.

One key covers every capability used here, so storage and PDF rendering share one credential and one request boundary.

## The request path

`ExportExample` is the small executable. It creates the storage bucket as part of startup, then calls `MatterExportService.export` with a matter-shaped input. The service does four things in order:

1. It converts the intake and signed-delivery fields to one CSV row.
2. It sends that row with `storage.object.put`.
3. It asks `storage.object.presign` for a GET URL with `expires_seconds` and `response_disposition`.
4. It sends the CSV text to `pdf.generate` as Markdown, with `store: true`.

Bucket creation is a setup step, not an assumed piece of account state. The bucket name is sent as `{name}` to `POST /v1/storage/bucket/create`. Object `bucket` and `key` values are URL path segments. The presign body contains `{op: "get", expires_seconds, response_disposition}`.

## Why this shape

The decision record is intentionally small. A server-side CSV response would keep the first implementation simple, but it makes large exports compete with the application request. A presigned object separates generation from download and gives the caller a bounded URL. A multipart upload is useful for large binary inputs, but a generated CSV row does not need that extra state machine.

The service keeps the domain decision visible: a matter whose deadline is within seven days becomes `FOLLOW_UP_REQUIRED`; a later deadline becomes `MONITOR`. The signed document date remains in the exported row so a reviewer can connect delivery evidence to the follow-up decision.

## Configuration and failure handling

`LayeredConfig` reads the API key and optional bucket name (`INFRAI_BUCKET`) from the environment and keeps the base URL in one place. Bucket setup is rerunnable: an already-existing bucket is accepted, while other errors still fail. `InfraiClient` uses an explicit method on every request, decodes the `{ok, data, error, metadata}` envelope before interpreting the HTTP status, and retries HTTP 429 with exponential delay while respecting `Retry-After`. Write requests carry a client idempotency key.

The focused test uses a fixed intake and asserts the deadline decision and the CSV fields. It does not contact the service. The executable requires `INFRAI_API_KEY` and performs the live export.

## Files

`src/main/java/com/example/legalexport/LayeredConfig.java` holds environment-backed settings. `InfraiClient.java` is the small HTTP client. `MatterExportService.java` contains the business workflow. `ExportExample.java` is the runnable integration-style entry point. `MatterExportServiceTest.java` is the deterministic boundary test.

## Architecture decision record

Decision: generate the CSV in the service, store it with `storage.object.put`, and hand back a GET presign. Render the same content with `pdf.generate` for a review document.

Trade-off: the service owns CSV formatting and the object key convention. That is more code than returning a response body, but it gives the legal-tech caller a durable export reference and keeps document delivery separate from request processing. The API key is never placed in source or returned to the browser.

## Before you deploy: Java Legal Matter Export

The snippet above stays copy-paste simple. Before you ship, a few **required** steps: The details below apply to Java Legal Matter Export.

**Account & key**

**Java Legal Matter Export:** Your key comes from the [Infrai console](https://infrai.cc) (Google/GitHub); one key, one bill, no SDK to install for any of it. Full account & top-up guide: https://docs.infrai.cc.

**Java Legal Matter Export: Storage**
- **Java Legal Matter Export:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Java Legal Matter Export:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.

**Java Legal Matter Export: PDF**
- **Java Legal Matter Export:** Generation draws on credit; large/complex documents cost more — watch `GET /v1/account/usage`.
