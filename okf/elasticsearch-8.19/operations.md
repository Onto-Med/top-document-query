---
type: Reference
title: Operations and response completeness
description: Response completeness, counts, bulk item outcomes, and refresh visibility.
tags: [elasticsearch, completeness, count, bulk, refresh]
status: draft
sources:
  - id: search
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/search-search.html
  - id: count
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/search-count.html
  - id: cat-count
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/cat-count.html
  - id: bulk
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/docs-bulk.html
  - id: refresh
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/docs-refresh.html
---

# Search success is more than an HTTP response

`timed_out: true` means the request timed out before completion; hits may be
partial or empty. `_shards` reports total, successful, skipped, and failed
shards. Unallocated shards are neither successful nor failed, so zero failed
shards alone is not a completeness proof.[^search]

Ordinary search defaults `allow_partial_search_results` to true. False makes
shard timeouts/failures produce an error rather than partial results. The
cluster default can be changed, so explicitly choose request policy when
completeness matters.[^search]

Derived consumer policy: distinguish transport failure, API failure, incomplete
response, successful empty results, and successful nonempty results. Evaluate
timeout and shard metadata before interpreting a short or empty page as
[pagination](pagination.md) exhaustion. This is guidance, not a claim that TOP
already implements such a policy.

# Totals, page size, and counts

`hits.total.value` must be read with `relation`: `eq` is accurate, `gte` is a
lower bound. `track_total_hits` defaults to accurate counting up to 10,000;
true requests exact totals at a performance cost, while false omits totals.
Counting accurately does not remove the offset result-window limit or make
an incomplete search complete.[^search]

For application counts, use the count API. It supports Query DSL in the body
or a `q` query string, but not both; absent a query it uses match-all. It accepts
multiple indices/aliases and returns `count` plus shard metadata.[^count]
CAT count is intended for human command-line/Kibana consumption, not application
integration.[^cat-count]

Derived guidance: preserve count errors instead of mapping them to zero, and
use the same intended scope and matching semantics when comparing a count with
search results. Separate requests need not describe the same view if data
visibility changes between them.

# Bulk outcomes are per operation

Bulk performs index/create/update/delete actions. Its response returns results
in submitted order; individual operation failure does not stop other operations.
`errors: true` means at least one operation failed. Inspect each item's action,
status, result, and error rather than treating a returned bulk response as
all-or-nothing success.[^bulk]

For the wire format, actions and payloads are NDJSON, not a JSON array:
`index` and `create` take a following source line; `update` takes a following
update body; `delete` takes no source line. The final line must end in a newline,
and lines must not be pretty-printed across delimiters. `create` rejects an
existing ID, while `index` adds or replaces.[^bulk]

Derived guidance: report successful and failed items separately. Do not retry
a whole mixed-success batch blindly; retry policy must consider each operation's
semantics and identity. No retry/failover behavior is asserted for TOP here.

# Write acknowledgement is not search visibility

| `refresh` | Documented visibility behavior |
|---|---|
| `false` (default) | Takes no refresh action; changes become visible later.[^refresh] |
| `true` or empty | Refreshes relevant primary/replica shards immediately, at a cost.[^refresh] |
| `wait_for` | Waits for refresh visibility before replying, normally without forcing a refresh.[^refresh] |

`wait_for` can force a refresh when listener slots are exhausted. If automatic
refresh is disabled, it can wait indefinitely until something causes a refresh.
Repeated `true` creates small segments with indexing/search/merge costs;
visibility requirements should drive the choice.[^refresh]

Bulk refresh affects only shards receiving that bulk's operations, not the
whole index. `refresh=wait_for` does not turn failed items into successes.
Item success and refreshed visibility are independent questions.[^bulk][^refresh]

See [identity](overview.md) for aliases and write targets, and
[Java client](java-client.md) for ownership and connection boundaries.

[^search]: Search API parameters and response body, Elasticsearch Guide 8.19.
[^count]: Count API, Elasticsearch Guide 8.19.
[^cat-count]: CAT count API, Elasticsearch Guide 8.19.
[^bulk]: Bulk API format, response body, and refresh, Elasticsearch Guide 8.19.
[^refresh]: `?refresh` behavior and trade-offs, Elasticsearch Guide 8.19.
