# Elasticsearch implementation review

## Scope and assessment

Read-only source review of `top-document-query` on `main`, following the query-expansion/provenance integration. The working tree was clean at review time. The POM specifies Elasticsearch Java and REST clients 8.19.23.

The architecture is reasonable and does not need a rewrite. Index scoping, provenance and streaming are stronger than query translation and highlighting. Correctness and failure-handling fixes are recommended before treating the adapter as robust.

No tests, Elasticsearch containers or network requests were run for this review. Findings are based on source inspection and existing test coverage, not live reproductions. Paths below are relative to `src/main/java/care/smith/top/top_document_query/`; line numbers describe the reviewed version and may move.

## Priority findings

### 1. Shared mutable translation context

**Priority: high.** `adapter/elasticsearch/ElasticsearchSong.java:8–29`; `SONG.java:96–105,126–131`.

`ElasticsearchSong.get()` returns a singleton. Its fluent `concepts(...)` and `lang(...)` methods mutate shared state. Interleaving two callers can overwrite a request's vocabulary or language before or during generation, producing incorrect queries or exceptions.

The mutable-state hazard is visible in the implementation; concurrent invocation in a particular deployment is an operational assumption.

**Recommendation:** give each translation its own context. Stateless operator implementations can remain shared. Add a deterministic interleaving regression test.

### 2. Negation is not compositionally safe

**Priority: high.** `adapter/elasticsearch/ElasticsearchNot.java:23`; `adapter/elasticsearch/ElasticsearchOr.java:24–25`.

Negation emits an ungrouped `NOT ...`, which OR concatenates directly. For example, `OR(A, NOT(B))` becomes `(A OR NOT B)`; double negation produces `NOT NOT A`. The official [8.19 query-string documentation](https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-query-string-query.html) warns that Boolean operators do not follow usual precedence rules and distinguishes required/prohibited occurrence semantics. Equivalence to the application Boolean expression must not be assumed.

**Evidence qualification:** source inspection establishes the generated strings, not their exact Elasticsearch truth tables. The documentation follow-up did not establish the parse tree or reproduce an exclusion outcome for these particular examples. The simple-query-string documentation's negation example concerns a different parser and is not proof of strict query-string behavior.

**Recommendation:** establish document-level Boolean truth-table tests, then encode negative operands compositionally if needed. Merely adding parentheses should not be assumed sufficient without checking Elasticsearch behavior. Include standalone NOT, OR with NOT, nested negation and double negation.

### 3. Literal vocabulary is interpolated as query syntax

**Priority: high.** `SONG.java:228–236`; `functions/SubTree.java:98–102`; `functions/XProd.java:60`; `adapter/elasticsearch/ElasticsearchDist.java:53–57`.

Titles and synonyms are concatenated without literal escaping. A title such as `name:foo` can become a field query; embedded quotes can break phrase syntax. Legitimate medical or generated vocabulary can therefore change query meaning or trigger parser errors.

**Recommendation:** distinguish literal vocabulary from already-compiled query expressions and encode the former safely. Do not blanket-escape finished queries or legacy query-valued expressions. Test punctuation, quotes, backslashes, reserved operators and multiword terms against actual matching behavior.

### 4. Highlight merging can fail successful searches

**Priority: high.** `adapter/elasticsearch/ElasticsearchAdapter.java:212–245`; `adapter/DocumentHit.java:141`.

`mergeHighlights` retains a fragment only when its case-sensitive regex finds the expected text. Elasticsearch can match through case normalization or stemming without producing that exact text. Unmatched fragments become an empty list, which `DocumentHit` then accesses using `get(0)`, causing an exception.

The merging loop also modifies a string builder while continuing to use match offsets from the original string. Multiple phrase matches can therefore corrupt replacements. Query components are interpolated into regex syntax without quoting.

**Recommendation:** preserve unmatched fragments, quote literal regex input, and construct replacements without stale offsets. Treat merging as optional post-processing that cannot invalidate successful retrieval. Cover case/stemming differences, no mergeable phrase, repeated phrases and regex punctuation.

### 5. Subtree loading requirements are combined incorrectly

**Priority: medium.** `SONG.java:80–91`.

Depth requirements are summed. Repeated references to `SubTree(C, -1)` and `SubTree(C, 1)` yield a combined requirement of zero, losing the unlimited requirement. The recursive branch inspecting referenced composite concepts also discards its returned requirement map.

Downstream dependency loading can consequently omit descendants and silently narrow the generated query.

**Recommendation:** merge maximum required depths with any negative/unlimited value taking precedence, and include requirements returned from referenced composites. Keep existing maximum/start-depth semantics unchanged. Test repeated bounded/unbounded references and subtree references inside composites.

### 6. Incomplete retrieval can look successful

**Priority: high for retrieval completeness.** `adapter/elasticsearch/ElasticsearchAdapter.java:306–312,634–651`.

Search responses are not checked for timeouts or failed shards, and requests do not explicitly disable partial search results. A partial response can be returned as ordinary results; a short streaming batch is treated as completion.

Separately, `count()` returns zero on an I/O failure, making an unavailable server look like an empty corpus.

**Recommendation:** distinguish incomplete or failed retrieval from successful empty results. Establish an explicit policy for timed-out/partial responses, apply it consistently to paged and streaming reads, and propagate count failures. Test response-level failures as well as transport exceptions.

## Additional concerns

- **Legacy pagination:** legacy paged methods inconsistently set sizes and exact total-hit tracking. Null/negative pages do not reliably return all documents despite the legacy method comment; omitted sizes use Elasticsearch defaults. Offset pagination also remains subject to the server's result-window limit. Keep its contract distinct from cursor-backed streams.
- **Annotation languages:** `util/Entities.java:211` dereferences `t.getLang().trim()` when a query language exists. Untagged annotations are constructible through `util/builder/Cat.java`. Make filtering null-safe without silently changing language-selection policy.
- **XProd operand validation:** `functions/XProd.java:53–60` filters empty operands but indexes the first survivor without handling zero survivors. It can also consume query-valued composite operands as literal phrase text, losing their semantics. Reject unsupported resolved operand kinds clearly rather than emitting misleading queries.
- **Query growth:** XProd materializes the vocabulary Cartesian product. Large expansions can cause memory pressure and oversized queries. Failure thresholds depend on vocabulary, analyzers and server limits; do not assume one universal clause-count limit.
- **Term retrieval consistency:** `queryForQueryString` uses `simple_query_string` without the configured search fields, unlike `execute`. Review whether term-retrieval methods should honor `search.fields` consistently. Term concatenation also accepts query syntax rather than explicitly encoding literal terms.
- **Authentication:** adapter-level authentication is not wired into the constructed Elasticsearch client; this limitation is already documented. HTTPS uses JVM trust configuration.
- **Endpoint fallback:** configured endpoints are tried during initialization only, not as ongoing per-request failover. This is documented behavior, not an undisclosed guarantee.

## What is well done

- Immutable request-specific index selection, validated against the configured allowlist; scoped views cannot expand an existing scope.
- Explicit document identity as `(dataSourceId, concrete index, documentId)` rather than ID alone.
- Exact-reference lookup retains eligible alias filtering and does not silently rebind to another same-ID document.
- PIT-backed `search_after` pagination with `_shard_doc` tie-breaking and all returned sort values carried forward.
- Clear ownership of transports: scoped views and injected-client adapters do not close a shared client.
- PIT cleanup on exhaustion and request failure, plus stream-close cleanup for early termination.
- Offline request-capture tests and live provenance acceptance tests.
- Positive AND/OR grouping, ordered vocabulary deduplication and explicit empty-SubTree rejection.

## Compatibility boundaries

`ElasticsearchDist` deliberately generates fuzziness for whitespace-free terms and phrase slop for phrases. Existing tests preserve this legacy behavior. Do not indiscriminately replace it with a different interpretation of distance. Analyzer tokenization can make whitespace an imperfect proxy for token count, so analyzer-sensitive cases need explicit coverage.

Preserve existing expression signatures, optional starting-depth semantics, source/index identity and literal-versus-query-valued expression distinctions when fixing the findings.

## Test evidence and gaps

Relevant existing tests under `src/test/java/care/smith/top/top_document_query/tests/`:

- `ElasticsearchIndexScopeTest.java`: offline request capture, index isolation, identity, cursor sort values, PIT cleanup and transport errors.
- `ElasticsearchExactReferenceAcceptanceTest.java`: live selected-scope identity, filtered aliases, rollover and exact reference filtering before pagination.
- `ElasticsearchAdapterTest.java`: basic retrieval/import and a positive AND translation case; its small corpus does not establish pagination or complex Boolean correctness.
- `SongTest.java`: mostly generated-expression/string assertions, including legacy Dist behavior and SubTree ranges.

Missing targeted coverage includes concurrent/interleaved translation contexts, negation truth tables, literal punctuation, highlight fallback/repeated phrases, timeout/shard-failure responses, repeated/composite subtree loading requirements, null annotation languages and invalid XProd operands.

## Suggested implementation order

1. Isolate translation context and add interleaving coverage.
2. Establish document-level Boolean/literal tests; fix negation and vocabulary encoding.
3. Make highlight processing safe and non-destructive.
4. Correct subtree requirement aggregation and composite traversal.
5. Make incomplete retrieval and count failures explicit.
6. Address secondary validation/pagination issues with separately agreed contracts.

Prefer bounded fixes and regression tests over a broad adapter rewrite. Live Elasticsearch tests require separate approval before starting containers or pulling images.
