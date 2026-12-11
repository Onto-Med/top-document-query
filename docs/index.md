# Start here: implementation status and verification history

**Current audit:** source inspection distinguishes implemented features, remaining integration work,
and retained compatibility below. No tests, containers, network requests or CI verification were run
for this documentation audit. Earlier user-reported CI and local results remain historical evidence,
not confirmation of current end-to-end readiness.

## Current task status

| Work | Status |
| --- | --- |
| Document-query v2 configuration, request-scoped indices, exact document identity and PIT streaming | Implemented; see the library boundary below. |
| API 0.15.0 index/reference/pipeline-binding contracts | Present in source; not an outstanding contract-design task as a whole. |
| Backend/frontend browsing, upload destination, pipeline server-input binding, exact document/phrase/cluster lookup | Implemented in the inspected integration branches; not newly runtime-verified. |
| Persisted concept-query index, scoped execution and exact saved-result identities | Partial: API/frontend carry index, but backend query persistence/execution and result maps still need migration. Historical result browsing is disabled in the frontend. |
| RAG | Selected-analysis process context is wired; exact citation references/filtering remain incomplete, and citation opening is disabled. |
| Full service endpoint-list forwarding/fallback | Partial: library stores lists; backend still projects legacy split addresses. |
| Semantic-bundle compiler and expression normalization | Implemented in the library, with focused tests present. |
| Library semantic-bundle backend integration and explicit frontend metadata | Open; existing frontend grouping is a separate path. |
| Legacy inventory L01–L11 | Retained compatibility/active bridges, not an authorized deletion backlog. |
| Legacy inventory L12: PIT wire shim | Removed; standard aligned-client PIT API is used. |
| Elasticsearch correctness/robustness findings | Open; review recorded, no fixes applied. |

Cross-project findings describe the current working source: document-query `main`, backend
`integration/query-expansion-adapter`, frontend `integration/query-expansion-provenance`, API
`query-expansion-adaper-improvements-integration`, and Concept Graphs `adapter-yml-improvements`.
They do not imply that these changes are merged or deployed.

## Read next

- [Cross-project impact](index-selection-impact.md): implementation boundary, source locations, pending work.
- [Legacy-removal inventory](legacy-removal-inventory.md): retained compatibility items L01–L11 and removal gates; L12 removed.
- [Semantic bundles](query-expansion-semantic-bundles.md): implemented library phases and remaining backend/presentation integration.
- [Elasticsearch review](elasticsearch-implementation-review.md): open correctness and robustness findings.
- [Configuration/usage guide](../src/test/resources/config/README.md) and
  [v2 example](../src/test/resources/config/Example_Adapter_v2.yml).

This file owns decision/review status and verification history. The other inventories own technical
locations and removal prerequisites. Prefer current source over stale prose; update both when they diverge.

## Agreed decisions

- Configure available document indices only under `source.indices`; no `readIndices`/`writeIndex` split.
  Choose the target in the operation/UI instead of relying on list order.
- Initial product policy: exactly one active index per browsing/query context; saved queries persist
  that choice. This is not shared global state. Existing library multi-index capabilities remain,
  but are not exposed as multi-select in the initial UI/API behavior. API contracts now include
  `ConceptQuery.index`, `DocumentReference` and pipeline input binding; query backend migration
  remains incomplete. Document provenance remains required.
- Keep one shared `source.batchSize` for Java retrieval/page sizes and Python ingestion fetches.
- Use ordered complete URI lists: Elasticsearch `connection.endpoints` and service
  `services.conceptGraph.endpoints` / `services.vectorStore.endpoints` (primary, then fallbacks).
- Preserve downstream ingestion mappings and concept-graph/vector-store settings: they have consumers.
- Keep the implemented `SearchCursor` pagination redesign after explicit user review: PIT snapshot,
  full server sort values, `_shard_doc` tie-breaker, and cursor cleanup. Do not revert it speculatively.
- Track retained compatibility before removing it. The compatibility rationale was explained;
  **no blanket legacy removal/deprecation is authorized**. The PIT shim (L12) was specifically
  approved for removal after aligning the target server and clients to 8.19.23.

## Implemented and user-reviewed here

| Area | Present implementation |
| --- | --- |
| YAML/schema | V1 and v2 loading, validation, duplicate/unknown/mixed-key rejection, v2 example. |
| Java configuration | V2 normalizes into existing flat getters; a public nested Java model does not exist yet. |
| Index scope | `forIndex()` / `forIndices()` return independent views sharing the client, without changing the allowlist. V2 multi-index reads require explicit scope. |
| Import/lookup | Single selected import destination; ID-only lookup requires one index; exact-reference lookup supports configured aliases. |
| Provenance | `DocumentReference`, `IndexedDocument`, indexed reads, and query-hit/CSV source/index fields. Old plain-document APIs remain. |
| Connections | Elasticsearch: complete URIs/HTTPS, ordered startup fallback, failed-transport cleanup, ownership-aware `close()`. Services: ordered lists loaded/validated; full-list runtime fallback still needs backend/Python integration. |
| Batching | PIT-backed `SearchCursor`, shared by query execution and document streams. |

Behavior changes to preserve explicitly in validation: query/stream failures now propagate
rather than look like empty final batches; invalid config throws instead of returning null; all failed
connection attempts throw; stream callers must close early-stopped streams. Endpoint paths/credentials
are rejected, not silently discarded. These changes must not be presented as behavior-neutral.

The original library implementation checkpoint changed only this repository. Since then,
sibling repositories have gained explicit-selection/provenance implementations described in the
current status table and impact inventory. This housekeeping audit was read-only outside `docs/`;
it does not establish end-to-end behavior or authorize further sibling-project changes.

## Pending decisions and authorization boundary

Remaining integration work includes backend query index persistence/scoped execution, exact saved-result
identity, full endpoint-list forwarding, RAG citation/filter contracts and the library semantic-bundle path.
API reference/index models and durable pipeline input binding already exist; do not list them as wholly
undecided. Global count/deduplication policy, legacy request/archive handling, eventual public Java
configuration shape and removal gates still require explicit decisions where applicable.

Earlier baseline local/CI results are recorded below. Authorization/access-control correctness and
current end-to-end readiness were not established by this source audit. These lists are **not instructions
to automatically implement sibling-project changes, remove compatibility APIs, or broaden the refactor**.

## Recorded verification — historical checkpoints

The entries below preserve their original dates and environments. “Latest” refers to those recorded
checkpoints, not a new verification during housekeeping; the current POM targets Java 25.

- Latest CI result (2026-10-30): user reports the workflow completed without problems/errors after
  the `search_after` fix, with clients/test server aligned to 8.19.23 and the PIT shim removed.
  This covers the existing workflow suites; the agent did not fetch the run or verify its totals.
- Latest local check (2026-10-30): the CI non-container selection passed offline through standard
  Maven: **43 tests, 0 failures/errors/skips**, including 12 existing `SongTest` cases and a new
  standard-client PIT regression. The serialized-search regression reproduced the empty
  `search_after` bug before the conditional fix and passed afterward. Compilation targets Java 21; the local check used JDK 24, while CI uses JDK 21.
- Earlier migration-focused selection: 30 tests passed through both the cached launcher and Maven.
  Approved Central downloads resolved the Surefire provider blocker; the temporary launcher is no
  longer required. The configuration guide retains the narrower targeted command.
- Current target setup assumes deployment on Elasticsearch 8.19.23: both Java clients and the test
  image now match it. Testcontainers modules use the 2.0.3 BOM; the shared core's exclusions are
  centralized in `dependencyManagement`, with one `testcontainers.version` property. The 43-test
  local check includes these changes; dependency-tree inspection is blocked by an uncached plugin.
- Historical user-supplied CI log (2026-10-29): **12 integration tests, 5 errors, 0 assertion failures/skips**.
  All five errors were PIT opening: Elasticsearch 8.8.1 rejected the empty body sent by the 8.18.8
  client. A bodyless/id-only compatibility shim was introduced, then removed with user approval on
  2026-10-30 after aligning clients and the target/test server to 8.19.23. `SearchCursor` now uses
  standard `openPointInTime()` and its typed response again; the agreed PIT pagination is unchanged.
  The aligned CI run progressed to search requests (see below). Do not infer continued 8.8 compatibility from this
  change. No local Docker execution was attempted.
- Earlier user-supplied CI log (2026-10-30, aligned versions): **12 tests, 5 search errors** from
  explicitly serialized `search_after: []`. Fixed by setting it only when sort values exist; the
  first request now omits it and later requests retain full server sort values. JSON assertions
  cover both shapes. All 43 non-container tests pass; the subsequent CI run passed per the user.
- Integration preparation completed: `AbstractElasticTest.initAdaper()` replaces the example's
  connection with the container's sole endpoint. The import test uses a separate v2 allowlist,
  explicit destination and scoped read without mutating the shared adapter; refresh replaces sleep.
  Test bytecode was checked; the first CI run reached these tests but failed on PIT opening.
  At that checkpoint, additional real-server coverage was pending. Current source now includes
  `ElasticsearchExactReferenceAcceptanceTest` for multi-index identity, filtered aliases, rollover and
  exact-reference paging, plus offline PIT/scope tests. This audit did not execute those tests or
  establish complete live fallback coverage.
- `git diff --check` passed at the implementation checkpoint; rerun after subsequent edits.

For subsequent runs, use the targeted command in the configuration guide; request approval before
network downloads or expensive/container suites. Do not assume ignored verification helpers still exist.

## CI: integration route

`.github/workflows/run-tests.yml` now defines independent checks on Ubuntu/JDK 25:

- Formatting (10-minute limit), non-container tests (10 minutes), and Elasticsearch integration
  (20 minutes). Formatting failure does not prevent tests; matrix fail-fast is disabled.
- Non-container selection:
  `!ElasticsearchAdapterTest,!TextFinderTest,!ElasticsearchExactReferenceAcceptanceTest`.
  Integration selection:
  `ElasticsearchAdapterTest,TextFinderTest,ElasticsearchExactReferenceAcceptanceTest`;
  Testcontainers starts Elasticsearch 8.19.23 and helpers, pulling missing images by default.
  No external Elasticsearch service is required. Keep these lists paired when adding container tests.
  For explicitly offline runs only, set `TESTCONTAINERS_PULL_POLICY` to
  `care.smith.top.top_document_query.tests.ElasticsearchExactReferenceAcceptanceTest$NeverPullPolicy`
  (quote the value in a shell to preserve `$`); all Elasticsearch and helper images must already be
  cached. CI does not enable this opt-in policy.
- Both suites upload `target/surefire-reports/` even after test failure, when available; artifacts
  `surefire-unit` / `surefire-integration` expire after 7 days.
- The existing `test` check remains an aggregate gate requiring formatting and both suites to pass.
- Main pushes/PRs and manual dispatch are supported. Manual dispatch becomes available once the
  workflow is on the default branch.
- Publishing authentication fix (2026-11-02): `create-package.yml` and `release.yml` now pass only
  `-s .mvn-ci.xml`. Repeated `-s` selects the first file, not a merge; previously dependency-read
  credentials were ignored. The shared settings now contain `top-api`/`simple-onto-api` read entries
  and a `github` publishing entry using workflow-token environment references. Existing credential
  references were preserved. Settings/command checks and offline Maven `validate` passed; no deploy
  or authenticated remote check was performed. The next publishing run must confirm token access.

YAML parsing, triggers, suite partition, and aggregate dependencies were checked locally using a cached
parser; this is not an Actions schema/actionlint validation. CI failures and the subsequent successful
run are recorded above from user reports; no run was triggered or fetched by the agent.
Package access uses existing CI secrets (values not inspected); fork PRs may lack them. Inspect all
checks and download reports on failure; workflow configuration alone is not test evidence.

## Keep the handoff current

- Read `git status` and relevant source before editing; do not overwrite user changes or assume commits.
- Update decision/review status here only when the user actually agrees or a new check is run.
- Update cross-project task status when that project's code changes; recheck its callers before claiming completion.
- Resolve/retire legacy IDs only after their removal gates are met; retain historical-data considerations.
- Keep detailed usage in the configuration guide, not duplicated throughout `docs/`.
