---
okf_version: "0.2"
---

# Elasticsearch 8.19

Curated, draft reference for Elasticsearch semantics relevant to TOP document
querying. Start with the overview; follow a concept only when needed.
All examples are illustrative and unexecuted. This bundle records no live
server checks, test results, CI results, or deployment evidence.

## Identity and analysis

* [Overview](overview.md) - Version scope, index and alias identity, and TOP boundaries.
* [Mappings and analysis](mappings-analysis.md) - Field types, analyzer pipelines, and German text analysis.

## Matching and presentation

* [Query syntax and Boolean composition](query-syntax-and-boolean.md) - Parser boundaries, literal escaping, and explicit Boolean structure.
* [Proximity](proximity.md) - Character edits, token positions, phrase slop, and intervals.
* [Highlighting](highlighting.md) - Whole-field output, fragments, offsets, and presentation limits.

## Retrieval and client ownership

* [Pagination](pagination.md) - Offset windows and PIT-backed search-after cursor invariants.
* [Operations](operations.md) - Response completeness, counts, bulk item outcomes, and refresh visibility.
* [Java client](java-client.md) - Client and transport lifecycle, connection security, and version qualifications.
