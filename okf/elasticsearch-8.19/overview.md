---
type: Reference
title: Elasticsearch 8.19 overview
description: Version scope, index and alias identity, and TOP boundaries.
tags: [elasticsearch, identity, versioning]
status: draft
sources:
  - id: aliases
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/aliases.html
  - id: search
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/search-search.html
  - id: id-field
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/mapping-id-field.html
  - id: installation
    resource: https://www.elastic.co/guide/en/elasticsearch/client/java-api-client/8.19/installation.html
---

# Scope and version

This bundle describes the **8.19 documentation series**, not all Elasticsearch
versions. The cited reference and client pages are archived: they state
“This documentation is no longer updated.” The retrieved installation example
uses Java client **8.19.26**; it is not patch-exact documentation for the
application's reported **8.19.23** dependencies.[^installation]

Examples throughout this bundle are unexecuted illustrations, not validated
requests for a particular TOP installation. No compatibility or ongoing endpoint
failover guarantee is inferred from this documentation.

# Index, alias, and document identity

An index alias names one or more indices; a data-stream alias names one or more
data streams. An alias cannot mix the two. Most APIs accept aliases instead of
concrete names, so a stable request target need not identify a stable physical
index.[^aliases]

Search hits report `_index`, the index containing that returned document, and
`_id`, which is unique **within that index**, not across every searched
index. Preserve both when retaining an exact document reference.[^search]
Elasticsearch can generate `_id` or accept an assigned ID. `_id` is not a
configurable mapping field and is restricted from sorting, aggregations, and
scripting; the docs recommend a separate doc-values-enabled field if those
uses are needed.[^id-field]

## Alias filters and writes

- Alias filters apply to Query DSL access, **not retrieval by ID**. An alias
  filter must not be assumed to constrain a direct get-by-ID request.[^aliases]
- For a multi-index alias, designate `is_write_index` to route writes;
  without it, writes are rejected. A single-index alias implicitly uses that
  index if no write index is set. Data-stream aliases do not get this implicit
  write target.[^aliases]
- The aliases API supports multi-action swaps, but its documented action
  results can also report partial success. Inspect `errors` and action results;
  the docs describe `must_exist: true` when the entire action list should fail
  on an action failure.[^aliases]

# TOP context — local observations, not Elasticsearch guarantees

The [implementation review](../../docs/elasticsearch-implementation-review.md)
reports application dependencies at 8.19.23 and a reference identity of
`(dataSourceId, concrete index, documentId)`. `dataSourceId` is a TOP identity
component, not Elasticsearch hit metadata. Concrete `_index` provenance is not
interchangeable with a TOP source ID or a configured alias name.

The review is source-inspection context, not a live semantic reproduction.
In particular, its negation concerns do not establish the exact parse or truth
table of `(a OR NOT b)`; see [Boolean composition](query-syntax-and-boolean.md).
The review owns the implementation backlog; this bundle does not reproduce it.

For application flow and configuration, use the
[TOP architecture bundle](../top-document-query-architecture/index.md).
For engine behavior, continue to [analysis](mappings-analysis.md),
[pagination](pagination.md), and [response completeness](operations.md).

[^aliases]: Aliases, Elasticsearch Guide 8.19.
[^search]: Search API response metadata, Elasticsearch Guide 8.19.
[^id-field]: `_id` field, Elasticsearch Guide 8.19.
[^installation]: Java API Client installation, 8.19 documentation series.
