# Cross-project index-selection impact

Read [handoff/status](index.md) first. This is a source-backed status inventory, **not implementation
or removal authorization**. Removal tracking: [L01–L12](legacy-removal-inventory.md).

## Audit boundary and scope

This update reuses a read-only source audit of current branch files: document-query `main`, backend
`integration/query-expansion-adapter`, frontend `integration/query-expansion-provenance`, API
`query-expansion-adaper-improvements-integration`, and concept-graphs `adapter-yml-improvements`.
These are branch/worktree findings, not claims of merged or deployed production behavior. No new tests,
network checks or CI verification were performed; historical validation remains in the handoff.
Authorization/access-control correctness and end-to-end readiness were not established by this audit.

Java/UI repositories are siblings under `~/Dev-Env-SSH/top-*`; Python is at `~/concept-graphs`.
Below, **DQ/B/F/A/C** denote document-query/backend/frontend/API/concept-graphs roots.
Backend Java paths are under `src/main/java/care/smith/top/backend/`; DQ Java paths are under
`src/main/java/care/smith/top/top_document_query/`. Line ranges identify the audited source snapshot.

`source.indices` lists allowed Elasticsearch document inputs/destinations, **not** Marqo embedding/RAG
indices, Neo4j corpus IDs or pipeline IDs. Initial product scope remains one active index per
browsing/query context, not one global choice shared by users. Library multi-index capabilities do
not authorize multi-select product behavior. Changing selection must not reinterpret existing identities.

## Per-operation status

“Implemented” below means present in source, not live integration or authorization assurance.

| Operation | Status and source evidence |
| --- | --- |
| Browse/name filter/page | **Implemented.** Backend scopes adapters with `forIndex(index)` and uses indexed browse/name/ID reads; graph filters use exact references. B `api/nlp/DocumentApiDelegateImpl.java:58–155`, `service/nlp/DocumentService.java:149–183`; F `src/pages/DocumentSearch.vue:109–191` supplies the selector and compatible analysis selection. |
| Upload/import | **Implemented.** Explicit destination and scoped polling: B document delegate `:251–266`; F `src/components/Documents/DocumentSearchForm.vue:851–889`. Not evidence of live ingestion. |
| Create/execute concept query | **Partial.** API `ConceptQuery.index` and frontend selection exist (A `schemas/top-api.yml:3594–3623`; F `src/components/Query/ConceptQueryForm.vue:219–261`). B `model/jpa/QueryDao.java:72–81,204–212` omits index; `service/nlp/DocumentQueryService.java:87–114` creates an unscoped adapter. Persistence/execution migration remains open. |
| Saved-query results | **Open; frontend safely disabled.** B query service `:180–223` still reconstructs ID-keyed offsets and an unscoped adapter; document delegate `:227–246` uses ID-only results. F search form `:322–339` explains why historical result browsing is unavailable. Never apply a newly selected index to old results. |
| Pipeline server input, JSON/multipart | **Implemented.** Explicit allowlisted index and trusted binding in both paths: B `api/nlp/ConceptPipelineApiDelegateImpl.java:178–209,245–259,281–294,411–417`. It no longer selects the first configured index. |
| Pipeline ZIP input | **Implemented separation.** B pipeline delegate `:234–242` rejects ZIP plus server/index selection; C `src/api/services/input_binding.py:39–57,143–166` has distinct ZIP rules. |
| Resume/restart | **Implemented binding validation/persistence.** C `input_binding.py:114–140` rejects mismatches and unbound existing artifacts, before ingestion in `src/api/pipeline.py:79–101`. Binding equality does not freeze alias membership or prove artifact reproducibility. |
| Publish clusters to Neo4j | **Implemented exact-reference server-document hydration.** B `service/nlp/ConceptClusterService.java:63–72,244–281`; ZIP publication is explicitly unsupported. No independent Elasticsearch write destination is needed. |
| Details/navigation/highlights; phrase/cluster filters | **Implemented.** Exact lookup in B document delegate `:172–214`, `api/nlp/PhraseApiDelegateImpl.java:69–113`, `ConceptClusterApiDelegateImpl.java:36–74`; indexed tuple filters in document service `:149–183`. F search form `:740–763` carries detail context. |
| RAG initialization/status/questions | **Partial/capability constrained.** F search form `:322–330,802–837` uses the selected verified analysis process, not a document-source ID. Supported whole-corpus process use does not establish exact citation references or scoped document filters. |
| RAG filters/source links | **Open; unsafe citation navigation disabled.** F `src/components/Documents/RAGQuestionDialog.vue:132–136` refuses citation detail without a verified exact reference. A YAML `:4258–4278` still has opaque `info` and ID-only `RAGFilter.docIds`. The former process-as-source lookup is not current behavior. |
| Counts | **Open integration/policy work.** B document service `:46–66` aggregates each adapter's unscoped `count()`; aggregation/deduplication semantics remain unresolved. |
| Python selected-index reads/check | **Implemented.** C `src/api/services/document_server.py:61–67,95–110,129–168` uses the selected index and emits concrete `_index` provenance. |
| Standalone Streamlit UI | **Retained free-text input.** C `src/gui/app.py:209–222`; a configured-choice selectbox remains a proposal. |

## Contract and library boundary

The authoritative API is **0.15.0**, not a wholly pending contract. A `schemas/top-api.yml` contains
`ConceptQuery.index` (`:3594–3623`), discovery indices (`:3666–3690`), `DocumentReference`
(`:4088–4110`), `ConceptGraphPipelineInput` (`:2990–3023`) and multipart source/index fields
(`:4185–4205`). There is no `QuerySource` schema in the audited YAML. Contract presence does not
complete backend query persistence, execution or historical-result migration. Schema changes belong
in authoritative YAML, not hand-edited generated consumers.

DQ implemented boundaries remain:

| Source | Responsibility |
| --- | --- |
| `adapter/config/AdapterConfigLoader.java`, `TextAdapterConfig.java`, `Connection.java` | V1/v2 normalization/validation and complete ordered endpoint storage; legacy projections retained. |
| `adapter/IndexSelection.java`, `TextAdapter.java`, `TextFinder.java` | Validated immutable scopes and adapter entry points; execution uses the supplied adapter, so callers must supply the intended scope. |
| `adapter/elasticsearch/ElasticsearchAdapter.java` | Scoped reads/imports, exact references, indexed reads, PIT batching and client ownership/fallback. |
| `adapter/DocumentReference.java`, `IndexedDocument.java`, `DocumentHit.java` | Exact identities and provenance-bearing results. |
| `converter/csv/CSVDataRecord.java`, `DocumentCSV.java` | Appended index/source provenance and exact-reference reader; legacy column APIs retained. |

Configuration guidance remains at [usage](../src/test/resources/config/README.md).
Typed public nested Java configuration and missing adapter-neutral indexed filter equivalents remain
decisions, not implemented replacements. Compatibility removal is separately gated in the inventory.

## Remaining integration and validation boundaries

- **Query backend/results:** persist and apply the chosen index; replace ID-keyed result maps and
  define safe treatment of historical archives before restoring result browsing.
- **Endpoint forwarding:** B pipeline delegate `:361–407` still projects URL/port/alternate URL;
  ordered full-list forwarding/fallback remains outstanding despite complete DQ endpoint storage.
- **Frontend routing/polish:** F search form `routeToDocumentQuery()` (`:796–802`) still forwards
  only `dataSourceId`, not index. Some inspected labels are hard-coded English; translations are not
  established complete. Sole-choice auto-selection exists in `DocumentSearch.vue:119–124` and
  `ConceptQueryForm.vue:219–224`; source presence is not independent product approval.
- **RAG:** selected-process support is not exact citation/filter provenance. Do not re-enable source
  links by treating process IDs or ID-only citations as document references.
- **Safety requirements:** enforce source access and configured allowlists server-side, including
  discovery; do not mutate shared configuration for request selection. Missing/empty inputs must not
  silently switch indices. Existing validation does not establish full access-control correctness.
- **Validation still needed:** duplicate IDs, concurrent differing scopes, destination creation,
  JSON/multipart consistency, query reload/export, resume mismatch and source links require focused
  integration/E2E evidence. No live CI or authorization assurance is asserted here.

## Python provenance versus internal storage

C `src/api/services/input_binding.py:59–75,125–166` persists durable server/ZIP bindings in
`input.json`; representation is no longer undecided. Python needs the selected server input, not
TOP's full adapter allowlist. Binding does not make uploaded ZIP documents server-addressable.

Do not conflate document selection with C `src/core/embedding_functions.py`,
`src/pipeline/steps/embedding_util.py`, `src/storage/marqo/embedding_store.py` or
`src/pipeline/document_addition.py`: those index/cache settings concern vector storage.
`src/api/services/rag_vectorstore.py` creates `<process>_rag`. Query expansion is not itself a
document-source read; subsequent execution still needs scope.

## Knowledge consulted in the original review

`concept-graphs/okf/concept-graphs-architecture/`: `index.md`, `modules/api.md`,
`modules/storage.md`, `modules/rag.md`. No concept-graphs behavior was changed by this documentation update.
