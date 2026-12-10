---
type: Architecture Reference
title: Expressions and text functions
description: Concept-to-query translation, function registration and subtree depth semantics.
tags: [architecture, expressions, subtree]
---

# Expressions and text functions

[Bundle index](index.md) · [Retrieval flow](overview.md)

## Concept-to-expression translation

[SONG](../../src/main/java/care/smith/top/top_document_query/SONG.java) holds a concept collection, language and function registry. `generate` resolves entity references, recursively evaluates composite-concept expressions and turns ordinary concepts into initial term expressions. Generated expression types distinguish `terms_initial`, `terms_processed` and `query`; these are stages in query construction, not separate stored TOP concept types.

[Entities](../../src/main/java/care/smith/top/top_document_query/util/Entities.java) supplies titles, synonyms and code vocabulary, with language filtering when a language is selected. `SONG.getQuery` uses an existing query string or OR-combines term values; initial multiword terms are quoted. [Exp](../../src/main/java/care/smith/top/top_document_query/util/builder/Exp.java) and [Val](../../src/main/java/care/smith/top/top_document_query/util/builder/Val.java) build TOP model expressions and values.

## Function layer

`SONG.getExpressionFunctions()` exposes metadata for And, Or, Not, Dist, SubTree and XProd. [ElasticsearchSong](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchSong.java) supplies Elasticsearch implementations of the Boolean/distance operations, plus shared structural functions.

| Function | Observed responsibility | Implementation |
| --- | --- | --- |
| And / Or | Generate operands and join query strings with parenthesized Boolean syntax. | [ElasticsearchAnd](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAnd.java), [ElasticsearchOr](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchOr.java) |
| Not | Prefix the first generated operand with `NOT`. | [ElasticsearchNot](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchNot.java) |
| XProd | Produce quoted term-pair combinations from two generated operands; output is processed terms. | [XProd](../../src/main/java/care/smith/top/top_document_query/functions/XProd.java) |
| Dist | Render term/phrase distance syntax (`~n`); already-generated queries are returned without adding distance. | [ElasticsearchDist](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchDist.java) |
| SubTree | Expand vocabulary over a supplied concept hierarchy; participates in descendant-loading preflight. | [SubTree](../../src/main/java/care/smith/top/top_document_query/functions/SubTree.java), [SubEntitiesNeeded](../../src/main/java/care/smith/top/top_document_query/functions/SubEntitiesNeeded.java) |

`TextAdapter.getSubconceptDepths` / `SONG.checkForSubconceptResolution` identify required descendant loading; callers must supply the actual concepts/dependencies before execution. Query generation does not fetch a concept tree from a backend repository.

### SubTree depth selection

[SubTree](../../src/main/java/care/smith/top/top_document_query/functions/SubTree.java) supports `SubTree(root [, maxDepth [, startDepth]])` with inclusive bounds and root depth **0**. The second argument remains the maximum (default **-1**; any negative maximum is unbounded); the third defaults to **0**, preserving existing calls. An explicit starting depth must be an exact nonnegative Java integer and cannot exceed a nonnegative maximum; invalid starts/ranges throw `IllegalArgumentException`.

- Children only: `SubTree(root, 1, 1)`.
- All descendants excluding the root: `SubTree(root, -1, 1)`.

Metadata now permits up to **3** arguments. Descendant-loading preflight still returns the **maximum depth**, not the start or range width. Empty selected vocabulary throws a descriptive `IllegalArgumentException` containing the root and bounds, replacing the prior NPE; it does not produce an empty query. See [runtime evidence](runtime.md#focused-implementation-test-evidence) for the focused test result and unverified broader scope.

## Extension and safety boundaries

[TextFunction](../../src/main/java/care/smith/top/top_document_query/functions/TextFunction.java) defines generation/display behavior. Adapter-specific function implementations own query-language semantics. [TextAdapter](../../src/main/java/care/smith/top/top_document_query/adapter/TextAdapter.java) also exposes query-expansion strategy metadata and a per-relation compilation override. The [bundle compiler](integrations.md#semantic-query-expansion) does not use that override.

[ElasticsearchAdapter.execute](../../src/main/java/care/smith/top/top_document_query/adapter/elasticsearch/ElasticsearchAdapter.java) contains an explicit TODO for oversized generated queries. Do not infer general expression validation, query-size limiting or arbitrary query-string escaping from the function metadata. [SongTest](../../src/test/java/care/smith/top/top_document_query/tests/SongTest.java) is the local starting point for query-generation examples and language behavior, not proof of every malformed-input case.
