---
okf_version: "0.2"
---

# TOP Document Query Architecture OKF Bundle

A small, source-backed navigation layer for this Java library, not an end-to-end TOP deployment specification. Links point to the inspected working-tree source; recheck them when behavior changes.

## Start here

- [Overview and entrypoints](overview.md): responsibilities, data flow, ownership boundaries.
- [Expressions and text functions](expressions.md): concept-to-query translation and adapter extension points.
- [Adapters, scope and provenance](adapters.md): configuration loading, index selection, document identity and stream lifecycle.
- [Concept Graphs and query expansion](integrations.md): HTTP managers, input bindings, NLP boundary and semantic compilation.
- [Runtime, tests and limitations](runtime.md): dependencies, coverage map and unverified integration boundaries.
- [Elasticsearch 8.19 knowledge](../elasticsearch-8.19/index.md): separate official-documentation reference for query semantics, analysis, highlighting, pagination and client operation; not a claim that TOP implements every documented capability.

## Existing documentation remains authoritative for its scope

- [README](../../README.md): public usage and integration caveats.
- [Configuration guide](../../src/test/resources/config/README.md): configuration/migration details.
- [Implementation handoff](../../docs/index.md): decisions, review status and historical verification (not a fresh test result).
- [Semantic-bundle handoff](../../docs/query-expansion-semantic-bundles.md): detailed query-expansion integration notes.

This first foundation intentionally omits exhaustive DTO/API inventories. The expressions page includes the implemented SubTree starting-depth contract; focused implementation-test evidence and its limits are recorded in the runtime page. No builds, tests, service calls or deployment checks were run by this documentation task.
