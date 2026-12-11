---
type: Reference
title: Pagination
description: Offset windows and PIT-backed search-after cursor invariants.
tags: [elasticsearch, pagination, pit, search-after]
status: draft
sources:
  - id: pagination
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/paginate-search-results.html
  - id: pit
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/point-in-time-api.html
---

# Offset pages are bounded

Search defaults to ten hits. `from` skips hits and `size` bounds returned hits;
these are not an “all documents” switch. By default, `from` plus `size` cannot
page beyond 10,000 hits, governed by `index.max_result_window`. Deep offset
pages require each shard to load preceding hits as well, increasing memory
and CPU costs.[^pagination]

Stateless pages can change order between requests. Lucene internal document
IDs used as tie-breakers can differ across replicas. Increasing the result
window does not by itself provide snapshot consistency.[^pagination]

# PIT plus search_after

`search_after` uses the last hit's sort values to request the next page.
Without a PIT, refreshes between requests can change ordering; a PIT preserves
the index view for successive searches. The docs recommend this combination
instead of scroll for deep pagination.[^pagination]

Cursor invariants:[^pagination][^pit]

1. Open a PIT against the intended target with `keep_alive`.
2. Search with `pit.id`; omit index, routing, and preference from that search
   because the PIT carries them.
3. Keep the **same query and sort definitions** for subsequent pages.
4. Copy **all** sort values from the last hit, in order, into `search_after`,
   including the PIT tie-breaker. Do not reconstruct them from document IDs.
5. Use the **latest returned PIT ID** for the next search; it can change.
6. Extend `keep_alive` sufficiently to reach the next request, not necessarily
   for the entire traversal.
7. Close the PIT promptly when finished; expiry is not a substitute for cleanup.

PIT searches automatically include `_shard_doc`, unique per document and stable
within that PIT. It can also be explicit. Sorting by `_shard_doc` with total-hit
tracking disabled is optimized for iterating all documents when relevance or
business ordering is unnecessary.[^pagination]

# Unexecuted request sequence

Open the target view with `POST /documents/_pit?keep_alive=1m`, then use the
returned ID. An illustrative first search body for `POST /_search` is:[^pit][^pagination]

```json
{
  "size": 100,
  "pit": { "id": "returned-pit-id", "keep_alive": "1m" },
  "query": { "match_all": {} },
  "sort": [{ "_shard_doc": "asc" }],
  "track_total_hits": false
}
```

For the next request, replace `pit.id` with the latest ID and add
`search_after` containing the preceding last hit's complete `sort` array.
The ID above is explanatory, not a usable server ID. Finish with
`DELETE /_pit` and a body containing the latest `id`.[^pagination][^pit]

# Lifecycle and completeness

Open PITs retain old segments, consuming disk space and file handles; updates
and deletes can also require retained live-document state in heap. A PIT does
not prevent its indices from being deleted.[^pit]

Opening a PIT defaults `allow_partial_search_results` to false; enabling it
can create a view with missing shards. This differs from the ordinary search
request default. Inspect PIT shard information and subsequent search responses;
a view's existence alone is not evidence of complete results.[^pit]

Derived application guidance: own cursor cleanup on exhaustion, error, and early
consumer termination. A short batch is not evidence of successful exhaustion
until [response completeness](operations.md) has been checked. Treat query,
scope, sort values, and PIT ID as one cursor contract, distinct from
[document identity](overview.md).

[^pagination]: Paginate search results, Elasticsearch Guide 8.19.
[^pit]: Point in time API, Elasticsearch Guide 8.19.
