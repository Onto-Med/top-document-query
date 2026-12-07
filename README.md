# TOP Document Query

## Introduction

`top-document-query` is a Java project that provides document search and clustering logic for the TOP Framework. See [top-deployment](https://github.com/Onto-Med/top-deployment) for documentation of the whole framework.

Its main features are:

- Interfaces for developers to implement document retrieval and query-language adapters, with an Elasticsearch text adapter provided.
- Managers for [Concept Graphs services](https://github.com/Onto-Med/concept-graphs), including `ConceptPipelineManager` and `QueryExpansionManager` in `care.smith.top.top_document_query.concept_graphs_api`.
- Query-expansion strategy resolution, TOP expression compilation, and semantic-bundle compilation/normalization.

## Text adapter configuration

Load YAML with `TextAdapterConfig.getInstance(path)` or `TextAdapter.getInstance(path)`. The loader supports legacy files (version 1, also the default when `configVersion` is omitted) and the version 2 layout:

```yaml
configVersion: 2
id: Example_Data_Source
title: Example Documents
adapter: care.smith.top.top_document_query.adapter.elasticsearch.ElasticsearchAdapter
connection:
  endpoints:
    - http://localhost:9200
source:
  indices:
    - documents
  batchSize: 30
search:
  fields:
    - text
pipeline:
  documentMapping:
    renameFields: {text: content}
    labelField: label
    idField: id
services:
  conceptGraph:
    endpoints:
      - http://localhost:9007
queryExpansion:
  enabled: true
```

- `source.indices` is the allowlist of concrete lowercase index/alias names, not an implicit write destination. Select request scope with `adapter.forIndex("documents")` or `forIndices(...)`; an unscoped v2 adapter selects a sole configured index automatically, but requires explicit selection for multiple indices. Imports require exactly one destination.
- `source.batchSize` is shared by Java retrieval/page sizes and downstream ingestion fetches. `search.fields` controls search/highlight fields; `pipeline.documentMapping` is for downstream ingestion, not Java document deserialization.
- `id` is the stable data-source identifier; `title` is optional display metadata. V2 YAML is normalized into existing Java getters such as `getIndex()` and `getField()`, not a public nested configuration model. Use the loader rather than binding v2 YAML directly to `TextAdapterConfig`.
- Invalid configurations throw `IllegalArgumentException`. The loader rejects unknown/mixed legacy-v2 keys and duplicate YAML keys. V2 requires `connection.endpoints` and `source.indices`.
- Indexed retrieval APIs and `DocumentHit.getReference()` retain document identity as `(dataSourceId, index, documentId)`; legacy document-only APIs discard that provenance. Close batched streams when stopping early, and close the owning Elasticsearch adapter after its views and streams are finished.

See the [configuration/usage guide](src/test/resources/config/README.md), [v2 example](src/test/resources/config/Example_Adapter_v2.yml), and [JSON schema](src/main/resources/text_adapter_config_schema.json) for details, migration notes, and request-scoped Java examples. The [implementation handoff](docs/index.md) records cross-project boundaries.

## Concept Graphs connection

The optional `services.conceptGraph.endpoints` list above supplies Concept Graphs connection candidates. `services.vectorStore.endpoints` uses the same layout for an optional vector store. Use complete HTTP(S) URIs without paths or embedded credentials.

Elasticsearch tries `connection.endpoints` in order at initialization; this is startup fallback, not per-request failover. Service endpoint lists are loaded and validated, but full-list runtime selection/fallback still requires backend/Python integration. Managers such as `QueryExpansionManager` take a single endpoint selected by the caller.

## Query expansion policy

A data source can declare support for backend-mediated Concept Graphs query expansion with this top-level setting (also shown in the complete v2 example):

```yaml
queryExpansion:
  enabled: true
```

[Concept Graphs](https://github.com/Onto-Med/concept-graphs) owns semantic query-expansion profiles and relations. TOP keeps the relation-to-query-building strategy mapping centralized in code instead of configuring it per data source.

The strategy names are domain-neutral retrieval intents. They should not expose concrete Boolean operators to users.

Supported strategy vocabulary:

- `alternatives`
- `optional_context`
- `require_context`
- `exclude_context`
- `recall_expansion`
- `specificity_focus`
- `proximity_context`
- `phrase_context`
- `ignore`

Available default strategies are defined centrally in `QueryExpansionStrategy`. Semantic relation IDs are mapped to strategies centrally in `QueryExpansionRelationStrategyResolver`. Backend services can expose a selected adapter's `TextAdapter.getQueryExpansionStrategyDefinitions()` to the frontend, similar to how TOP expression functions are exposed via `SONG.getExpressionFunctions()`.

The current default TOP compiler maps supported strategies to existing expressions such as `OR`, `AND`, or `NOT` in `QueryExpansionExpressionCompiler`. Adapters can override `TextAdapter.compileQueryExpansionRelation(...)` and `TextAdapter.getQueryExpansionStrategyDefinitions()` if they support more specific behavior. This mapping is intentionally hidden from domain users and should not be duplicated in the frontend.

Default expression mapping:

- `alternatives` → `OR(source, target)`
- `optional_context` → `OR(source, target)`
- `require_context` → `AND(source, target)`
- `exclude_context` → `AND(source, NOT(target))`
- `recall_expansion` → `OR(source, target)`
- `specificity_focus` → `AND(source, target)`
- `ignore` → no expression

Additional generic text-expression mappings:

- `proximity_context` → `Dist(XProd(source, target), 5)`
- `phrase_context` → `XProd(source, target)`

The proximity distance is currently a default compiler constant and can become configurable later if needed. Runtime behavior still depends on the selected adapter's support for the generated TOP text functions.

### Manager/client and integration boundary

`QueryExpansionManager` wraps the Concept Graphs HTTP client with `getProfiles()`, `getProfile(name)`, and `expand(Map<String, Object>)`. Profile calls return typed metadata; expansion forwards a request map and returns an optional response map. HTTP response errors yield an empty `Optional`; other failures may propagate. The manager does not build a semantic request, enforce adapter enablement, resolve returned concept IDs, or create saved TOP concepts.

Profiles are selected by the caller and owned by Concept Graphs. The configuration's legacy `profile` and `relations` fields remain deprecated compatibility fields; new configurations should use `enabled` and centralized strategy resolution instead. The flag alone does not activate a Concept Graphs server or configure an LLM. Request construction, including any LLM configuration required by the service, remains the integrating caller's responsibility; backend integration can supply server-owned LLM settings. This library does not implement a Concept Graphs activation/default-LLM redesign or HTTP grounding.

### Semantic bundles and normalization

`QueryExpansionBundleCompiler.compile(edges)` accepts resolved `QueryExpansionRelationEdge` values containing a mapping ID, relation ID, strategy, and source/target TOP entity IDs. It groups edges by mapping, relation, strategy, and connected component, deduplicates/orders them deterministically, and returns bundles retaining contributing IDs, edges, and a compiled expression. It does not resolve Concept Graphs IDs or consume backend API request/response classes.

`QueryExpansionExpressionNormalizer` flattens associative `AND`/`OR`, removes duplicate operands, and safely factors common conjuncts. For example, required-context edges from `infarction` to `aspirin` and `clopidogrel` can produce:

```text
AND(infarction, OR(aspirin, clopidogrel))
```

Exclusion bundles group targets per source as `AND(source, NOT(OR(targets)))`, rather than OR-ing independent exclusions. Phrase/proximity pairs remain intact; `ignore` produces no bundle. The bundle compiler uses the default expression compiler directly, not the adapter's per-relation override hook.

Integrating backend code must translate semantic responses into resolved edges, preserve selected mapping identities, handle unresolved endpoints, invoke compilation, and construct/present concept drafts. Persistence and frontend presentation belong to their respective applications. Backend integration may compile individual relation edges without invoking the bundle compiler; library bundle support does not imply backend bundle integration. These library components do **not** establish end-to-end backend/frontend readiness. Focused coverage lives in `QueryExpansionTest`, `QueryExpansionBundleCompilerTest`, and `QueryExpansionExpressionNormalizerTest`.

## Authentication

Framework-inherited authentication with adapter-level overrides is an intended integration model, but this library does not yet wire those overrides into the Elasticsearch client. HTTPS uses the JVM's default trust configuration; do not put credentials in endpoint URIs.
