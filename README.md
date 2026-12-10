# Flattening a creator delivery PDF

The maintainer command is:

```sh
./run-example.sh sample-form.pdf
```

It sends a media delivery record to `MediaDeliveryService`. The service creates the configured bucket, fills an AcroForm, flattens it, and archives the returned PDF. Set `INFRAI_API_KEY` first. The bucket name comes from `INFRAI_BUCKET`; it is created during startup, so a new account has the same setup path as an existing one.

Infrai keeps this example small: one key and one base URL cover both PDF processing and object storage. The Java client reads the response envelope before considering the HTTP status. A business rejection is returned as a service error; transport failures remain transport failures. Retries for writes carry the delivery id as `idempotency_key` where the endpoint accepts it.

## The decision

`pdftk` and `pypdf` are reasonable local tools, but they leave ingestion, job polling, and creator delivery as separate application concerns. This repository chooses a thin Spring-style service boundary around two Infrai calls. The decision is useful when the input PDF is already available as bytes and the output must be retained under a controlled object key.

The one real gotcha is field names: `pdf.form.fill` receives `pdf`, `fields`, and `flatten`; storage presigning uses `expires_seconds`, not a similarly named duration field. This example uses direct `storage.object.put` for the final archive so the byte flow stays visible.

## Request shape

The workflow accepts `MediaDeliveryRequest(deliveryId, pdfBytes, creatorName, title)`. The form fields are `creator_name` and `title`. A successful result is `MediaDeliveryResult(deliveryId, archiveKey, flattenedPdfBytes)`, where `archiveKey` is `media/{deliveryId}/flattened.pdf`.

The same `INFRAI_API_KEY` and `https://api.infrai.cc/v1` base URL are used for `pdf.form.fill` and `storage.object.put`. The code deliberately uses explicit `POST` and `PUT` methods and checks `{ok,data,error,metadata}` before reading data.

## Verify locally

The deterministic test proves the business choice: a creator delivery is flattened and its archive key is stable. It does not contact the network.

```sh
./run-test.sh
```

To run the live example, provide a real PDF and environment values:

```sh
export INFRAI_API_KEY='your-key'
export INFRAI_BUCKET='creator-deliveries'
./run-example.sh sample-form.pdf
```

The example prints the delivery id and archive key after both operations succeed.

## ADR record

Status: accepted. Local PDF tooling was rejected for this service because it would require a second delivery path and separate operational controls. A remote form operation plus object archive gives one observable transition: `RECEIVED -> FLATTENED_AND_ARCHIVED`. The boundary is intentionally narrow; authentication, request decoding, and the domain decision are visible in the source.

## Production notes: Media PDF Form Delivery Java

That's the minimal version. Before running this for real: The details below apply to Media PDF Form Delivery Java.

**Account & key**

**Media PDF Form Delivery Java:** Grab a key at the [Infrai console](https://infrai.cc) — one key and one bill across AI, email, storage and the rest, all plain REST. Billing & account docs: https://docs.infrai.cc.

**Media PDF Form Delivery Java: PDF**
- **Media PDF Form Delivery Java:** Generation draws on credit; large/complex documents cost more — watch `GET /v1/account/usage`.

**Media PDF Form Delivery Java: Storage**
- **Media PDF Form Delivery Java:** Create the bucket with the right ACL/region up front (`POST /v1/storage/bucket/create`); set CORS for browser uploads (`POST /v1/storage/bucket/set_cors`).
- **Media PDF Form Delivery Java:** Presigned URLs expire — set the shortest workable lifetime. Persistent objects bill by GB·month; set a TTL/lifecycle so unused blobs are reclaimed.
