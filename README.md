# TOP Document Query

## Introduction

`top-document-query` is a Java project that provides document search and clustering logic for the TOP Framework. See [top-deployment](https://github.com/Onto-Med/top-deployment) for documentation of the whole framework.

Its two main features are:

- Interfaces for developers to implement adapters that generate queries in a specific query language. An Elasticsearch text adapter is provided.
- `care.smith.top.top_document_query.concept_graphs_api.ConceptPipelineManager`, which connects to and exposes functionality of [Concept Graphs services](https://github.com/Onto-Med/concept-graphs).

## Text adapter configuration

Implemented adapters can be referenced and configured via YAML files, which are parsed into `TextAdapterConfig`.

Example:

```yaml
# Distinct name of the adapter
id: Example_Data_Source
# Fully qualified class name of the TextAdapter implementation
adapter: care.smith.top.top_document_query.adapter.elasticsearch.ElasticsearchAdapter
connection:
  url: http://localhost
  port: 9200
index:
  - documents
field:
  - text
batchSize: 30
replaceFields: {'text': 'content'}
labelKey: label
```

## Concept Graphs connection

Adapters can reference a [Concept Graphs service](https://github.com/Onto-Med/concept-graphs):

```yaml
conceptGraph:
  connection:
    url: http://localhost
    port: 9007
```

This connection is used by TOP backend services that call [Concept Graphs](https://github.com/Onto-Med/concept-graphs) functionality such as concept pipelines, RAG, and query expansion.

## Query expansion policy

A data source can enable backend-mediated Concept Graphs query expansion.

```yaml
queryExpansion:
  enabled: true
```

[Concept Graphs](https://github.com/Onto-Med/concept-graphs) owns semantic query-expansion profiles and relations. TOP keeps the relation-to-query-building strategy mapping centralized in code instead of configuring it per data source.

The strategy names are domain-neutral retrieval intents. They should not expose concrete Boolean operators to users.

Initial strategy vocabulary:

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

Initial expression mapping:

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

## Authentication

Authentication details can be overwritten on adapter level, but are declared first at framework level.
