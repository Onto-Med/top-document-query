---
type: Reference
title: Mappings and analysis
description: Field types, analyzer pipelines, and German text analysis.
tags: [elasticsearch, mappings, analysis, german]
status: draft
sources:
  - id: text
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/text.html
  - id: keyword
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/keyword.html
  - id: custom
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/analysis-custom-analyzer.html
  - id: standard-tokenizer
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/analysis-standard-tokenizer.html
  - id: german
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/analysis-lang-analyzer.html
  - id: match
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-match-query.html
---

# Choose the field by matching semantics

| Field | Intended use | Important boundary |
|---|---|---|
| `text` | Human-readable full text | Values become analyzed terms; not raw-string equality.[^text] |
| `keyword` | IDs, codes, tags, structured values | Suitable for term-level queries, sorting, and aggregations; inspect normalizer and length limits.[^keyword] |
| text with keyword multi-field | Search and whole-value sorting/aggregation | Each representation has its own mapping behavior.[^text] |

A keyword normalizer defaults to absent, keeping the value as-is. `ignore_above`
can leave long values unindexed; default dynamic string mapping creates a
keyword sub-field with `ignore_above: 256`. Do not infer indexed keyword
coverage merely from a value being present in source.[^keyword]

# Analysis is a pipeline

A custom analyzer comprises zero or more character filters, one tokenizer,
and zero or more token filters. Their configuration is part of the matching
contract, not just a display preference.[^custom]

The `standard` tokenizer uses Unicode Text Segmentation rules, not a split
on literal spaces. Its documented example splits `Brown-Foxes` into `Brown`
and `Foxes`, while retaining `dog's` as one token.[^standard-tokenizer]
Consequently, a whitespace-free application operand need not be one indexed
term; see [proximity](proximity.md).

For text fields, `analyzer` supplies index and search analysis unless overridden
by `search_analyzer`; `search_quote_analyzer` selects phrase search analysis.
Text defaults to indexing positions. Arrays insert a positional gap, default
100, to limit phrase matches across separate values.[^text]

`match` analyzes its input and builds Boolean matching over the resulting
terms. Its `operator` defaults to OR; AND requires the analyzed terms.
If analysis removes all terms, `zero_terms_query` defaults to `none`; choosing
`all` explicitly changes that to match-all behavior.[^match]

# German analysis

The language-analyzer page's **German section** shows a reconstruction with
this sequence:[^german]

```text
standard tokenizer
→ lowercase
→ german_stop (stopwords: _german_)
→ german_keywords (keyword_marker for stemming exclusions)
→ german_normalization
→ german_stemmer (language: light_german)
```

The German section permits overriding stopwords with `stopwords` or
`stopwords_path` and says to remove the keyword-marker filter when no words
need stemming exclusion. This describes the official reconstruction, not
proof of any deployed TOP analyzer.[^german]

# Application guidance — derived, not measured

Record the actual field mappings and both index/search analyzer choices when
reasoning about results. Design future analyzer-sensitive cases around
punctuation, normalization, stopwords, and phrases rather than assuming input
spelling survives unchanged. No token outputs for a TOP deployment were
measured here.

Analysis also explains why [quotes](query-syntax-and-boolean.md) are not raw
substring matching and why [highlight offsets](highlighting.md) cannot be
replaced by literal-vocabulary regex assumptions.

[^text]: Text type family and text mapping parameters, Elasticsearch Guide 8.19.
[^keyword]: Keyword type family and mapping parameters, Elasticsearch Guide 8.19.
[^custom]: Create a custom analyzer, Elasticsearch Guide 8.19.
[^standard-tokenizer]: Standard tokenizer and documented example, Elasticsearch Guide 8.19.
[^german]: Language analyzers, German analyzer subsection, Elasticsearch Guide 8.19.
[^match]: Match query, Elasticsearch Guide 8.19.
