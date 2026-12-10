---
type: Architecture Reference
title: Adapters, scope and provenance
description: Adapter configuration, index selection, document identity and stream lifecycle.
tags: [architecture, adapters, provenance]
---

# Adapters, scope and provenance

[Bundle index](index.md)

## Configuration boundary

[AdapterConfigLoader](../../src/main/java/care/smith/top/top_document_query/adapter/config/AdapterConfigLoader.java) reads YAML, detects duplicate keys, selects version 1 when `configVersion` is absent, rejects unsupported versions and validates the resulting configuration. Separate v2 input records reject unknown/mixed-layout properties. V2 is normalized into the existing flat [TextAdapterConfig](../../src/main/java/care/smith/top/top_document_query/adapter/config/TextAdapterConfig.java) getters, not a public nested Java configuration model.

| V2 setting | Java responsibility |
| --- | --- |
| `source.indices` | Allowlist of indices/aliases, not an implicit write destination. |
| `source.batchSize` | Shared retrieval/page size and downstream ingestion setting. |
| `search.fields` | Elasticsearch search/highlight fields. |
| `pipeline.documentMapping` | Downstream ingestion mapping (`replaceFields`, `labelKey`, `otherId`), not Java document deserialization. |
| `services.conceptGraph` / `services.vectorStore` | Optional service connection configuration; does not itself start a service. |

See the [configuration guide](../../src/test/resources/config/README.md) and [schema](../../src/main/resources/text_adapter_config_schema.json) for full usage. Configuration values/credentials are deliberately not reproduced here.

## Request scope

[IndexSelection](../../src/main/java/care/smith/top/top_document_query/adapter/IndexSelection.java) is immutable and validates nonempty, unique selections against the configured allowlist. V2 multi-index adapters require explicit read selection; a single configured index is selected automatically. Legacy v1 retains its index-name normalization/default-read behavior.

[ElasticsearchAdapter.forIndex/forIndices](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java) return views sharing a client, without mutating shared selection. A view may narrow but not expand an existing scope. Import and ID-only single-document lookup require one selected index. The abstract [TextAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/TextAdapter.java) defaults explicit selection/provenance APIs to unsupported operations where an adapter has not implemented them; do not assume all future adapters inherit Elasticsearch capabilities.

## Identity is more than document ID

- [DocumentReference](../../src/main/java/care/smith/top/top_document_query/adapter/DocumentReference.java): `(dataSourceId, index, documentId)` identifies a server document.
- [IndexedDocument](../../src/main/java/care/smith/top/top_document_query/adapter/IndexedDocument.java): provenance-preserving wrapper for document reads.
- [DocumentHit](../../src/main/java/care/smith/top/top_document_query/adapter/DocumentHit.java): query result with reference fields, document, score and highlight offsets. Legacy construction may lack reference fields.
- Legacy `Document`-only APIs remain but discard source/index provenance. Prefer indexed APIs when persisting a selection or handling colliding IDs.

`ElasticsearchAdapter.getDocument(reference, simplified)` checks source ownership and resolves the exact concrete index through the eligible selected indices/aliases. It must not silently substitute another document with the same ID. Coverage is located in [ElasticsearchIndexScopeTest](../../src/test/java/care/smith/top/top_document_query/tests/ElasticsearchIndexScopeTest.java) and the real-server [ElasticsearchExactReferenceAcceptanceTest](../../src/test/java/care/smith/top/top_document_query/tests/ElasticsearchExactReferenceAcceptanceTest.java).

## Resource lifetime and failures

[ElasticsearchAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java) owns the transport only when it creates it. Injected-client adapters and scoped views do not close the shared transport; the owner must outlive them.

Its internal `SearchCursor` backs query and batched document streams with a point-in-time snapshot, `name.keyword` plus `_shard_doc` sorting, and all returned sort values for `search_after`. The first request omits `search_after`. Exhaustion/failure closes the PIT; stream close also releases it. **Close early-stopped streams explicitly** (for example with try-with-resources). Search failures propagate rather than masquerading as an empty final batch. Paged read APIs are separate from these cursor-backed streams.

Connection candidates are tried in order during initialization, with failed transports cleaned up; this is startup fallback, not per-request failover. See [runtime limitations](runtime.md#limitations-and-evidence-gaps).
