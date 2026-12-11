---
type: Reference
title: Java API Client
description: Client and transport lifecycle, connection security, and version qualifications.
tags: [elasticsearch, java, lifecycle, connections]
status: draft
sources:
  - id: lifecycle
    resource: https://www.elastic.co/guide/en/elasticsearch/client/java-api-client/8.19/object-lifecycles.html
  - id: connecting
    resource: https://www.elastic.co/guide/en/elasticsearch/client/java-api-client/8.19/connecting.html
  - id: installation
    resource: https://www.elastic.co/guide/en/elasticsearch/client/java-api-client/8.19/installation.html
---

# Components and ownership

The Java API Client separates typed API classes, a JSON object mapper, and an
HTTP transport implementation. `ElasticsearchClient` exposes core APIs; the
connecting example wires a low-level `RestClient`, `RestClientTransport`, and
`JacksonJsonpMapper` together.[^connecting]

| Object | Documented lifecycle |
|---|---|
| Object mapper | Stateless, thread-safe, potentially expensive to create.[^lifecycle] |
| Transport | Thread-safe; owns network resources; must be explicitly closed.[^lifecycle] |
| Client | Immutable, stateless, thread-safe, lightweight wrapper; closing closes its transport.[^lifecycle] |
| Builder | Mutable, not thread-safe, transient; do not reuse after `build()`.[^lifecycle] |
| Request/API object | Immutable, thread-safe, reusable.[^lifecycle] |

Derived guidance: designate one owner for a shared transport. Borrowers or
scoped views should not close it out from under other clients. Client
thread-safety does **not** make surrounding mutable vocabulary, language, or
translation context thread-safe. Prefer request-specific builder/context state.

# Connecting securely

Authentication is managed by the low-level REST client. The documentation
shows an API-key Authorization header and, separately, a credentials provider
for username/password authentication. Configuring a field in an application
adapter does not prove that the underlying client uses it.[^connecting]

The secure examples use an `SSLContext` created from a CA certificate or CA
fingerprint, configure it on the HTTP client, and explicitly select `https`.
Authentication, TLS trust, and selecting HTTPS are separate configuration
responsibilities.[^connecting]

Unexecuted wiring outline, **not** complete secure connection configuration:

```java
// restClient must already have the intended HTTPS, trust, and auth setup.
ElasticsearchTransport transport =
    new RestClientTransport(restClient, new JacksonJsonpMapper());
ElasticsearchClient client = new ElasticsearchClient(transport);
// Use client; the designated owner closes it when all borrowers are done.
client.close();
```

This adapts the documented component wiring and close behavior, not a
compile-checked application example.[^connecting][^lifecycle]
Let client serialization handle JSON; query-language escaping remains a separate
concern described in [query syntax](query-syntax-and-boolean.md).

# Version and evidence boundaries

These are archived 8.19 client pages, explicitly no longer updated. The
installation page's dependency example is **8.19.26**. The local review reports
application dependencies **8.19.23**; do not describe the cited pages as a
patch-exact 8.19.23 contract.[^installation]

The consulted pages do not establish server/client compatibility guarantees,
patch-specific differences, or ongoing endpoint failover. These require
separate evidence, not inference from an initialization example or a list of
configured endpoints. No connection or service operation was performed here.

Use the [overview](overview.md) for local architecture/review links and
[operations](operations.md) for response-level success and visibility semantics.

[^lifecycle]: Object life cycles and thread safety, Java API Client 8.19.
[^connecting]: Connecting, Java API Client 8.19.
[^installation]: Installation dependency example, Java API Client 8.19.
