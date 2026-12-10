---
type: Architecture Reference
title: Overview and entrypoints
description: Library responsibilities, retrieval flow and ownership boundaries.
tags: [architecture, entrypoints]
---

# Overview and entrypoints

[Bundle index](index.md)

## Role

`top-document-query` is a Maven Java library. Its [POM](../../pom.xml) depends on `top-api` for TOP models, Elasticsearch clients for retrieval and Spring WebFlux for external HTTP calls. It does not declare a standalone application launcher. TOP backend/frontend orchestration and the Python Concept Graphs service are outside this repository's implementation boundary.

## Main entrypoints

| Caller need | Entry point | Responsibility |
| --- | --- | --- |
| Load a data source | [TextAdapterConfig.getInstance](../../src/main/java/care/smith/top/top_document_query/adapter/config/TextAdapterConfig.java), [TextAdapter.getInstance](../../src/main/java/care/smith/top/top_document_query/adapter/TextAdapter.java) | Load/validate YAML; reflectively construct the configured adapter with a `TextAdapterConfig` constructor. |
| Search/browse/import | [ElasticsearchAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java) | Scoped retrieval, query execution, highlights, document import and client ownership. |
| Execute a prepared TOP query | [TextFinder](../../src/main/java/care/smith/top/top_document_query/adapter/TextFinder.java) | Hold a query, entity/dependency maps and adapter; delegate execution. |
| Generate a query expression | [SONG](../../src/main/java/care/smith/top/top_document_query/SONG.java), [ElasticsearchSong](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchSong.java) | Resolve concepts and dispatch text functions; Elasticsearch-specific query syntax. |
| Operate Concept Graphs | [ConceptPipelineManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/ConceptPipelineManager.java), [RAGManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/RAGManager.java), [QueryExpansionManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/QueryExpansionManager.java) | Blocking HTTP client facades, not local NLP/LLM execution. |
| Compile resolved semantic relations | [QueryExpansionBundleCompiler](../../src/main/java/care/smith/top/top_document_query/query_expansion/QueryExpansionBundleCompiler.java) | Deterministic bundles of TOP expressions; no concept persistence. |

## Retrieval flow

1. Caller loads configuration and selects a request-scoped adapter view when needed.
2. Caller supplies a `ConceptQuery`, entities and dependency IDs. `TextAdapter.buildConceptHierarchy` attaches child `SingleConcept` objects to the supplied entities; it is not a repository fetch operation and mutates those objects.
3. `ElasticsearchAdapter.execute` creates an `ElasticsearchSong`, applies query language and generates the selected root concept's expression.
4. Generated values become an Elasticsearch query-string request over configured search fields. Results stream as batches of `DocumentHit`, including source/index identity, scores and highlights.
5. Caller consumes and closes the stream; the owning adapter must outlive scoped views and streams.

Sources: [TextAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/TextAdapter.java) (`buildConceptHierarchy`), [ElasticsearchAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java) (`execute`, `SearchCursor`). See [expressions](expressions.md) and [adapters](adapters.md) for the contracts.

## Boundary to keep explicit

Library support for index selection, typed pipeline input or query-expansion bundles does not prove that sibling applications persist/expose/use those features. This bundle describes Java behavior observed here, not integration readiness. Existing cross-project decisions are tracked separately in [docs/index.md](../../docs/index.md).
