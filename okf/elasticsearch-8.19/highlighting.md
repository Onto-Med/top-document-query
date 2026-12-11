---
type: Reference
title: Highlighting
description: Whole-field output, fragments, offsets, and presentation limits.
tags: [elasticsearch, highlighting, offsets]
status: draft
sources:
  - id: highlighting
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/highlighting.html
---

# Highlights are presentation, not matching proof

Highlights appear under each hit's `highlight` element, organized by field.
Highlighters extract terms without fully reflecting Boolean query logic;
complex nested bools and `minimum_should_match` can highlight text that does
not correspond to the query matches. A snippet is therefore not a Boolean
explanation or independent evidence of eligibility.[^highlighting]

The actual field content is required. If the field is not separately stored,
Elasticsearch loads `_source` and extracts the relevant field. `unified` is
the default highlighter for text and keyword fields; `plain` and `fvh` are
other lexical choices.[^highlighting]

# Whole field versus fragments

`number_of_fragments: 0` returns the **entire highlighted field**, rather
than an empty output or bounded fragment list. In this mode `fragment_size`
is ignored. For fragmented output, defaults are five fragments and size 100
characters. `order: score` ranks fragments by highlighter relevance; otherwise
fragments appear in field order.[^highlighting]

Unexecuted request-body illustration:[^highlighting]

```json
{
  "query": { "match": { "content": "heart failure" } },
  "highlight": {
    "encoder": "html",
    "fields": {
      "title": { "number_of_fragments": 0 },
      "content": { "number_of_fragments": 3, "fragment_size": 150 }
    }
  }
}
```

This illustrates settings, not a guarantee that every hit has both highlights.
`require_field_match` defaults true. `no_match_size` defaults 0, returning
nothing when there is no matching fragment. `highlight_query` can differ from
the search query, and Elasticsearch does not validate their containment, so
legitimate search results can lack highlights.[^highlighting]

# Original offsets and analyzed tokens

Highlighters use start/end character offsets in the original text. Unified
highlighting can use postings offsets (`index_options: offsets`), term vectors
(`with_positions_offsets`), or reanalysis with an in-memory index. FVH requires
term vectors. These choices trade index storage against highlight work;
plain reanalysis of large text can require substantial time and memory.[^highlighting]

Analyzed tokens need not equal the displayed text. The official worked example
uses a stemmed `onli` token with offsets into original `only`. Those offsets
locate original characters; they do not imply literal vocabulary strings
will be recoverable by a case-sensitive regex.[^highlighting]

Plain highlighting has a default analyzed-character limit of 1,000,000,
controlled by `index.highlight.max_analyzed_offset`. Request-level
`max_analyzed_offset` can stop processing earlier, leaving later text
unhighlighted; it does not override a lower index limit.[^highlighting]

# Derived application guidance

Treat post-processing as optional presentation. Preserve useful snippets when
literal phrase merging finds nothing, and do not let an absent fragment list
invalidate otherwise valid search hits. If doing string replacements, distinguish
original offsets from offsets after edits; escape literal regex input separately
from [query syntax](query-syntax-and-boolean.md).

`encoder: html` HTML-escapes snippet text before adding highlight tags; default
encoding does not. This option is not a blanket guarantee for arbitrary
application rendering or tag handling.[^highlighting]
See [analysis](mappings-analysis.md) and [completeness](operations.md) for
matching and response concerns independent of display.

[^highlighting]: Highlighting, settings, offsets strategy, and worked example, Elasticsearch Guide 8.19.
