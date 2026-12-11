---
type: Reference
title: Query syntax and Boolean composition
description: Parser boundaries, literal escaping, and explicit Boolean structure.
tags: [elasticsearch, query-string, boolean, escaping]
status: draft
sources:
  - id: strict
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-query-string-query.html
  - id: simple
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-simple-query-string-query.html
  - id: bool
    resource: https://www.elastic.co/guide/en/elasticsearch/reference/8.19/query-dsl-bool-query.html
---

# Three surfaces, not one language

| Surface | Parsing and composition |
|---|---|
| `query_string` | Strict syntax; invalid syntax errors; default operator OR.[^strict] |
| `simple_query_string` | Limited fault-tolerant syntax; ignores invalid portions; default OR.[^simple] |
| Structured `bool` Query DSL | Explicit required, optional, filtering, and prohibited clauses.[^bool] |

Strict query-string `AND`, `OR`, `NOT` and symbolic equivalents do not follow
usual precedence rules. The docs recommend parentheses when combining them;
`+` means required and `-` prohibited. Text separated by operators is still
analyzed. Quoted phrases are also analyzed, potentially with a quote analyzer,
not necessarily matched as verbatim substrings.[^strict]

Simple-query-string operators include `+`, `|`, `-`, quotes, trailing `*`,
parentheses, and `~N`. Its `flags` control enabled syntax (`ESCAPE` enables
backslash escaping; `NONE` disables operators). Escape its supported operator
characters with a preceding backslash; do not copy the strict parser's entire
reserved-character contract. These are not a substitute specification for the
strict parser.[^simple]

For **simple_query_string**, the official default-OR example `foo bar -baz`
can match any document without `baz`, as well as positive matches. The docs
use `foo bar +-baz` for a positive disjunction with exclusion. This example
does **not** establish how strict `query_string` parses `(a OR NOT b)`.[^simple]

# Literal input versus compiled expressions

Strict reserved characters are:[^strict]

```text
+ - = && || > < ! ( ) { } [ ] ^ " ~ * ? : \ /
```

A literal reserved character normally needs a query-language backslash, and
JSON must escape that backslash again. The official JSON example is
`"kimchy\\!"`. **`<` and `>` cannot be escaped** to prevent strict-parser range
interpretation; the docs describe removing them from the query string.[^strict]
This is a parser limitation, not permission to silently delete legitimate
vocabulary. Application policy should explicitly reject or choose an appropriate
structured query path rather than silently changing the user's term.

Keep these layers separate:

1. Literal vocabulary versus a deliberately compiled query expression.
2. Query-language escaping for the chosen parser.
3. JSON string encoding of that query text.
4. Java string-literal encoding, when the JSON/query text appears in Java source.

For example, runtime query text `kimchy\!` is Java string literal
`"kimchy\\!"`; a JSON serializer then produces the JSON string above.
This layering illustration is unexecuted. Let the client serialize JSON;
do not manually add JSON escapes to values passed to a builder.
Escaping syntax neither preserves punctuation through analysis nor guarantees
exact source-string matching. Do not blanket-escape compiled expressions.
Specify intended fields rather than accidentally relying on the strict
parser's default field setting, whose default is `*`.[^strict]

# Explicit Boolean semantics

`must` requires every clause and contributes scores; `filter` requires clauses
without scoring. `must_not` excludes matching documents in filter context.
`should` is governed by `minimum_should_match`: default 1 with should clauses
and no must/filter, otherwise 0. Nested bools support composition.[^bool]

## Derived illustration: source OR NOT target

This unexecuted construction is **derived from bool semantics**, not copied
from an official example. Each `match` represents analyzed matching on
`content`; the complement is relative to the request's eligible universe.[^bool]

```json
{
  "query": {
    "bool": {
      "should": [
        { "match": { "content": "source" } },
        {
          "bool": {
            "must": [{ "match_all": {} }],
            "must_not": [{ "match": { "content": "target" } }]
          }
        }
      ],
      "minimum_should_match": 1
    }
  }
}
```

The explicit positive universe avoids relying on pure-negative parser
adjustments. A document matching both operands remains eligible through
`source`; moving `must_not` outside would instead impose a global exclusion.
Explicit `minimum_should_match: 1` keeps the disjunction required if outer
filters are later added. “Not target” means not matching the target query,
not absence of a literal substring. These are logical deductions, not observed
server results.[^bool]

# Unresolved parser boundary

The consulted docs do not establish the exact parse tree or truth table for
strict `(a OR NOT b)`, `NOT NOT a`, or parenthesized variants. Do not assert
that a particular outcome was reproduced. Parser-specific integration truth
tables remain necessary for standalone NOT, OR-with-NOT, nested NOT, and double
negation. Simplifying double negation in an application Boolean AST is a
recommendation, not a documented parser behavior.

See [analysis](mappings-analysis.md) for term meaning and
[proximity](proximity.md) for the two meanings of `~N`.

[^strict]: Query string query, Elasticsearch Guide 8.19.
[^simple]: Simple query string query, Elasticsearch Guide 8.19.
[^bool]: Boolean query, Elasticsearch Guide 8.19.
