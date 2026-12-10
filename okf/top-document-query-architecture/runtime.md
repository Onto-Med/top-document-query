---
type: Architecture Reference
title: Runtime, tests and limitations
description: Runtime dependencies, test coverage and unverified integration boundaries.
tags: [architecture, runtime, testing]
---

# Runtime, tests and limitations

[Bundle index](index.md)

## Runtime shape

The inspected [pom.xml](../../pom.xml) targets Java **25** and packages `care.smith.top:top-document-query:0.10.0` as a library. Key dependencies are `top-api:0.15.0`, Spring WebFlux 6.2.14 and Elasticsearch Java/REST clients 8.19.23. Model and Spring/Jackson types are partly supplied through dependencies; do not treat this repository as their schema owner. There is no application/service startup procedure to run here.

Elasticsearch is required for actual retrieval/import; Concept Graphs is required for external pipeline/RAG/semantic expansion calls. Pure expression/compiler tests do not need those services. Client ownership and stream cleanup are described in [adapters](adapters.md).

## Test map (source inventory, not execution results)

Tests are under [src/test/java/care/smith/top/top_document_query](../../src/test/java/care/smith/top/top_document_query).

| Area | Useful starting files |
| --- | --- |
| Query strings/functions/language | [SongTest](../../src/test/java/care/smith/top/top_document_query/tests/SongTest.java) |
| Config/schema/index rules | [TextAdapterConfigTest](../../src/test/java/care/smith/top/top_document_query/tests/TextAdapterConfigTest.java), [SchemaValidationTest](../../src/test/java/care/smith/top/top_document_query/tests/SchemaValidationTest.java), [IndexSelectionTest](../../src/test/java/care/smith/top/top_document_query/tests/IndexSelectionTest.java) |
| Document identity and hits | [DocumentReferenceTest](../../src/test/java/care/smith/top/top_document_query/tests/DocumentReferenceTest.java), [DocumentHitTest](../../src/test/java/care/smith/top/top_document_query/tests/DocumentHitTest.java) |
| Scope/PIT serialized transport behavior | [ElasticsearchIndexScopeTest](../../src/test/java/care/smith/top/top_document_query/tests/ElasticsearchIndexScopeTest.java) |
| Elasticsearch service behavior | [ElasticsearchAdapterTest](../../src/test/java/care/smith/top/top_document_query/tests/ElasticsearchAdapterTest.java), [TextFinderTest](../../src/test/java/care/smith/top/top_document_query/tests/TextFinderTest.java), [ElasticsearchExactReferenceAcceptanceTest](../../src/test/java/care/smith/top/top_document_query/tests/ElasticsearchExactReferenceAcceptanceTest.java) |
| Expansion policy/bundles/normalization | [QueryExpansionTest](../../src/test/java/care/smith/top/top_document_query/tests/QueryExpansionTest.java), [QueryExpansionBundleCompilerTest](../../src/test/java/care/smith/top/top_document_query/tests/QueryExpansionBundleCompilerTest.java), [QueryExpansionExpressionNormalizerTest](../../src/test/java/care/smith/top/top_document_query/tests/QueryExpansionExpressionNormalizerTest.java) |
| Pipeline binding and graph provenance | [ConceptPipelineManagerInputBindingTest](../../src/test/java/care/smith/top/top_document_query/concept_graphs_api/ConceptPipelineManagerInputBindingTest.java), [GraphProvenanceTest](../../src/test/java/care/smith/top/top_document_query/concept_graphs_api/GraphProvenanceTest.java) |

[run-tests.yml](../../.github/workflows/run-tests.yml) defines formatting, non-container tests and Elasticsearch integration jobs on JDK 25. Its integration selection is `ElasticsearchAdapterTest,TextFinderTest,ElasticsearchExactReferenceAcceptanceTest`; the non-container selection excludes those same classes. Testcontainers provides the integration environment. Workflow configuration is not evidence that a particular run passed. Historical user-reported and local verification belongs to [docs/index.md](../../docs/index.md), whose older environment statements may differ from today's POM/workflow.

## Focused implementation-test evidence

The starting-depth implementation handoff reports `mvn -o -Dtest=SongTest test` under a scoped JDK 25: **18 tests passed**, with no failures, errors or skips, including the empty-selection error behavior. This evidence is supplied by the implementation task, not a rerun by this documentation task. It does not establish full-suite, Elasticsearch integration or end-to-end readiness; independent source review remains separate.

## Limitations and evidence gaps

- **No documentation-task runtime validation:** this task ran no build, test, network or service checks. Apart from the focused handoff result above, test names/fixtures describe coverage intent, not current passing status.
- **Cross-project readiness unverified:** Java capability does not prove sibling backend/frontend or deployed Python support for scope, durable pipeline input or expansion bundles.
- **Connections:** Elasticsearch fallback is initialization-only; service endpoint-list runtime fallback remains an integration gap. Managers accept one endpoint selected by callers. See [README](../../README.md) and [AbstractExternalManager](../../src/main/java/care/smith/top/top_document_query/concept_graphs_api/AbstractExternalManager.java).
- **Authentication:** the README explicitly states adapter overrides are not yet wired into the Elasticsearch client. HTTPS uses JVM trust defaults; endpoint URIs must not embed credentials. No credential/config secrets were inspected for this bundle.
- **Expression limits:** generated-query sizing/splitting remains a TODO in [ElasticsearchAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java); do not infer general validation from function metadata.
- **Depth extension scope:** [Expressions](expressions.md#subtree-depth-selection) records the implemented starting-depth contract. Focused SongTest evidence does not verify deployed backend/frontend consumption of the updated library.

This foundation does not inventory every CSV converter, DTO, error branch or external endpoint. Extend only when a concrete navigation/maintenance need arises, keeping source links and uncertainty labels current.
