---
type: Architecture Reference
title: Concept Graphs and query expansion
description: External service managers, NLP boundaries and semantic query compilation.
tags: [architecture, concept-graphs, query-expansion]
---

# Concept Graphs and query expansion

[Bundle index](index.md)

## HTTP boundary, not embedded NLP

[AbstractExternalManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/AbstractExternalManager.java) constructs a Spring `WebClient` with one caller-selected endpoint and a default 16 MiB codec memory limit. Public manager calls use blocking results; use of WebFlux does not make these facades nonblocking. Accessibility checks and manual connection switching exist, but automatic traversal of configured service endpoint lists is not implemented here.

[ConceptPipelineManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/ConceptPipelineManager.java) starts JSON/multipart pipelines, retrieves processes/graphs/statistics/status/configurations and stops/deletes processes. Endpoint constants and transport DTOs live under [concept_graphs_api/model](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model). The actual graph/NLP pipeline runs in Concept Graphs, not in this Java manager. [NLPUtils](../../src/main/java/care/smith/top/top_document_query/util/NLPUtils.java) only lowercases, trims and replaces whitespace with underscores; it is not a tokenizer, embedding model or semantic expansion engine.

[RAGManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/RAGManager.java) delegates initialization, status and questions to the external RAG API; filtered questions send `doc_ids`. That ID-list interface should not be mistaken for the Java exact `DocumentReference` lookup contract.

## Pipeline inputs and graph provenance

Typed `startPipeline` overloads accept [ServerInputBinding](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model/ServerInputBinding.java) (`kind=server`, source ID, index) or [FreshZipInput](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model/FreshZipInput.java). Server request builders reserve the top-level `input` field and require duplicate source/index fields in document-server configuration to match exactly. Older untyped overloads remain; their existence is not evidence that they enforce the new typed contract.

`getDefaultPipelineConfiguration` returns editing defaults without a persisted input binding; `getStoredPipelineConfiguration` retrieves a typed durable binding. [StoredInputBinding](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model/StoredInputBinding.java) distinguishes server and stored-ZIP inputs. See [ConceptPipelineManagerInputBindingTest](../../src/test/java/care/smith/top/top_document_query/concept_graphs_api/ConceptPipelineManagerInputBindingTest.java) for request-building, transport fixtures and strict stored-input expectations.

[PhraseDocumentObject](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model/PhraseDocumentObject.java) requires exactly one server `DocumentReference` or [UploadReference](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/model/UploadReference.java). Its display `id` is not a replacement for provenance. [GraphProvenanceTest](../../src/test/java/care/smith/top/top_document_query/concept_graphs_api/GraphProvenanceTest.java) covers both forms, malformed input and mapping behavior. These Java contracts do not establish remote service deployment compatibility.

## Semantic query expansion

[QueryExpansionManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/QueryExpansionManager.java) lists/gets typed semantic profiles and forwards an expansion request map, returning an optional response map. HTTP response errors produce empty optionals; other failures may propagate. It does not construct semantic requests, enforce adapter enablement, configure an LLM, resolve returned concept IDs or save TOP concepts.

The local compilation path is separate from the HTTP client:

1. [QueryExpansionRelationStrategyResolver](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionRelationStrategyResolver.java) centralizes relation-to-strategy policy; [QueryExpansionStrategy](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionStrategy.java) exposes retrieval-intent metadata.
2. [QueryExpansionExpressionCompiler](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionExpressionCompiler.java) translates strategies into TOP expressions: alternatives/optional-context/recall → OR; required-context/specificity → AND; exclusion → AND with NOT; proximity → `Dist(XProd(source,target),5)`; phrase → XProd; ignore → absent expression.
3. [QueryExpansionBundleCompiler](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionBundleCompiler.java) consumes already-resolved relation edges. It deterministically deduplicates/orders and groups by mapping, relation, strategy and connected component. Exclusions group targets per source as `AND(source,NOT(OR(targets)))`. Other supported component expressions combine with OR.
4. [QueryExpansionExpressionNormalizer](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionExpressionNormalizer.java) flattens associative AND/OR, deduplicates and factors safe common conjuncts. Bundles retain contributing identities/edges and the compiled expression.

The bundle compiler invokes the default compiler directly, **not** `TextAdapter.compileQueryExpansionRelation` overrides. Callers must resolve semantic IDs, preserve mapping identity, handle unresolved endpoints and create/present drafts themselves. Neither the `queryExpansion.enabled` setting nor these compiler classes prove backend/frontend bundle integration. Detailed integration notes remain in [docs/query-expansion-semantic-bundles.md](../../docs/query-expansion-semantic-bundles.md).
