---
type: Reference
title: Proximity and distance
description: Character edits, token positions, phrase slop, and intervals.
tags: [elasticsearch, proximity, fuzziness, intervals]
status: draft
sources:
  - id: phrase
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-match-query-phrase.html
  - id: fuzzy
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-fuzzy-query.html
  - id: strict
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-query-string-query.html
  - id: intervals
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-intervals-query.html
---

# Distance has different units

| Form | Meaning |
|---|---|
| `word~N` in strict query string | Character-edit fuzziness.[^strict] |
| `"multiple words"~N` in strict query string | Phrase proximity over analyzed positions.[^strict] |
| `match_phrase` with `slop` | Analyzed phrase matching with positional allowance.[^phrase] |
| `intervals` | Explicit rules for order, gaps, alternatives, and positional relationships.[^intervals] |

Fuzzy edits include insertion, deletion, substitution, and adjacent-character
transposition when enabled. Expansion can be costly; `max_expansions` defaults
to 50. Query-string fuzziness must not be assumed to combine with wildcards:
the docs say one of the operators is not applied.[^fuzzy][^strict]

`match_phrase` analyzes input before building the phrase query. `slop` defaults
to 0; a transposition costs 2. Slop is not a universal count of intervening
original words and is not a character-edit budget. If analysis removes all
tokens, `zero_terms_query` defaults to `none`, with `all` an explicit
alternative.[^phrase]

Unexecuted phrase illustration, not a TOP request contract:[^phrase]

```json
{
  "query": {
    "match_phrase": {
      "content": { "query": "heart failure", "slop": 1 }
    }
  }
}
```

# Explicit positional structure

Intervals `match` rules analyze text. `max_gaps: 0` requires adjacency;
`-1` removes the width restriction. `ordered` defaults to false. `all_of`
requires its rules; `any_of` supplies alternatives. Nested rules can use
separate gap restrictions.[^intervals]

Unexecuted illustration of ordered adjacent analyzed terms:[^intervals]

```json
{
  "query": {
    "intervals": {
      "content": {
        "match": {
          "query": "heart failure",
          "max_gaps": 0,
          "ordered": true
        }
      }
    }
  }
}
```

Interval filters express containment, overlap, before/after, and negative
positional relationships. They are not equivalent to excluding every document
that contains a target query. Intervals are always minimized, which can produce
surprising interactions with filters and gap limits.[^intervals]
The cited page contains a contradictory final explanation of ordering; use its
parameter definition and correctly labelled examples: `ordered: true` requires
order, not arbitrary ordering.[^intervals]

# TOP convention — separate from engine semantics

The local [review](overview.md) reports that `Dist` selects fuzziness for
whitespace-free operands and phrase slop for phrases. That is a legacy TOP
convention, **not an Elasticsearch tokenization guarantee**. The
[analyzer](mappings-analysis.md) determines terms and positions.

Derived design guidance: specify whether a requirement concerns character edits,
operand-internal phrase gaps, gaps between compound operands, ordering, or
positional exclusion before selecting a query representation. No detailed span
API contract is claimed here; the consulted evidence covers intervals.

[^phrase]: Match phrase query, Elasticsearch Guide 8.19.
[^fuzzy]: Fuzzy query, Elasticsearch Guide 8.19.
[^strict]: Query string query, fuzziness and proximity, Elasticsearch Guide 8.19.
[^intervals]: Intervals query, Elasticsearch Guide 8.19.
