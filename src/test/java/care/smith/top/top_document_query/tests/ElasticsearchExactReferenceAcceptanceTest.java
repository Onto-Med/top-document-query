package care.smith.top.top_document_query.tests;

import static org.junit.jupiter.api.Assertions.*;

import care.smith.top.top_document_query.adapter.DocumentReference;
import care.smith.top.top_document_query.adapter.config.Connection;
import care.smith.top.top_document_query.adapter.config.TextAdapterConfig;
import care.smith.top.top_document_query.adapter.elasticsearch.ElasticsearchAdapter;
import co.elastic.clients.elasticsearch.ElasticsearchClient;
import co.elastic.clients.elasticsearch._types.query_dsl.Query;
import co.elastic.clients.json.jackson.JacksonJsonpMapper;
import co.elastic.clients.transport.rest_client.RestClientTransport;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.apache.http.HttpHost;
import org.elasticsearch.client.RestClient;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.testcontainers.images.ImagePullPolicy;
import org.testcontainers.utility.DockerImageName;

/** Live selected-scope acceptance, not authentication or live backend response mapping. */
@Timeout(120)
public class ElasticsearchExactReferenceAcceptanceTest {
  /** Use TESTCONTAINERS_PULL_POLICY with this class to cover ES and helper images alike. */
  public static class NeverPullPolicy implements ImagePullPolicy {
    @Override
    public boolean shouldPull(DockerImageName imageName) {
      return false;
    }
  }

  private static DocumentElasticsearchContainer container;
  private static RestClientTransport transport;
  private static ElasticsearchClient client;

  @BeforeAll
  static void startOwnedContainer() {
    container = new DocumentElasticsearchContainer();
    container.withImagePullPolicy(new NeverPullPolicy());
    container.withEnv("ES_JAVA_OPTS", "-Xms512m -Xmx512m");
    container.withCreateContainerCmdModifier(
        cmd -> cmd.getHostConfig().withMemory(1536L * 1024 * 1024));
    container.withStartupTimeout(Duration.ofSeconds(90));
    container.start();
    transport =
        new RestClientTransport(
            RestClient.builder(HttpHost.create(container.getHttpHostAddress())).build(),
            new JacksonJsonpMapper());
    client = new ElasticsearchClient(transport);
  }

  @AfterAll
  static void stopOwnedContainer() throws Exception {
    try {
      if (transport != null) transport.close();
    } finally {
      if (container != null) container.stop();
    }
  }

  private record Fixture(String original, String replacement, String alias) {}

  private Fixture fixture() throws Exception {
    String prefix = "exact-" + UUID.randomUUID();
    Fixture f = new Fixture(prefix + "-old", prefix + "-new", prefix + "-selected");
    for (String index : List.of(f.original(), f.replacement())) {
      client
          .indices()
          .create(c -> c.index(index).settings(s -> s.numberOfShards("1").numberOfReplicas("0")));
    }
    addAlias(f.original(), f.alias());
    return f;
  }

  private void addAlias(String index, String alias) throws Exception {
    client
        .indices()
        .updateAliases(u ->
            u.actions(a ->
                a.add(v ->
                    v.index(index)
                        .alias(alias)
                        .filter(q -> q.prefix(t -> t.field("name.keyword").value("visible-"))))));
  }

  private void put(String index, String id, String text, boolean visible) throws Exception {
    client.index(i ->
        i.index(index)
            .id(id)
            .document(
                Map.of(
                    "id",
                    "business-" + id,
                    "name",
                    (visible ? "visible-" : "hidden-") + id,
                    "text",
                    text)));
    client.indices().refresh(r -> r.index(index));
  }

  private ElasticsearchAdapter adapter(String source, String alias) {
    TextAdapterConfig config = new TextAdapterConfig();
    config.setConfigVersion(2);
    config.setId(source);
    config.setIndex(new String[] {alias});
    config.setBatchSize(1);
    Connection connection = new Connection();
    connection.setEndpoints(List.of("http://" + container.getHttpHostAddress()));
    config.setConnection(connection);
    return new ElasticsearchAdapter(config, client).forIndex(alias);
  }

  @Test
  void collisionsRetainHitIdentityAcrossIndicesAndSources() throws Exception {
    Fixture f = fixture();
    put(f.original(), "same_id", "original 😀\r\ntext", true);
    put(f.replacement(), "same_id", "replacement", true);
    addAlias(f.replacement(), f.alias());
    String secondAlias = f.alias() + "-second-source";
    addAlias(f.replacement(), secondAlias);
    var first = adapter("source-a", f.alias());
    var second = adapter("source-b", secondAlias);
    var original = new DocumentReference("source-a", f.original(), "same_id");
    var replacement = new DocumentReference("source-a", f.replacement(), "same_id");
    var otherSource = new DocumentReference("source-b", f.replacement(), "same_id");
    assertEquals("original 😀\r\ntext", first.getDocument(original, false).orElseThrow().getText());
    assertEquals("replacement", first.getDocument(replacement, false).orElseThrow().getText());
    assertEquals("replacement", second.getDocument(otherSource, false).orElseThrow().getText());
    assertThrows(IllegalArgumentException.class, () -> first.getDocument(otherSource, false));
    assertThrows(IllegalArgumentException.class, () -> second.getDocument(replacement, false));
    Set<DocumentReference> found = new HashSet<>();
    for (int page = 0; page < 2; page++) {
      var hits = first.searchIndexedDocuments(Query.of(q -> q.matchAll(m -> m)), page, false);
      assertEquals(2, hits.getTotalElements());
      assertEquals(1, hits.getNumberOfElements());
      var hit = hits.getContent().getFirst();
      assertEquals("same_id", hit.reference().documentId());
      assertEquals("business-same_id", hit.document().getId());
      assertTrue(found.add(hit.reference()));
    }
    assertEquals(Set.of(original, replacement), found);
    var secondHit =
        second
            .searchIndexedDocuments(Query.of(q -> q.matchAll(m -> m)), 0, false)
            .getContent()
            .getFirst();
    assertEquals(otherSource, secondHit.reference());
    assertNotEquals(replacement, secondHit.reference());
  }

  @Test
  void filteredMissingAndRolledOutOriginalsNeverRebind() throws Exception {
    Fixture f = fixture();
    put(f.original(), "same_id", "authoritative original", true);
    put(f.original(), "hidden", "filter excluded", false);
    put(f.replacement(), "same_id", "same-id replacement", true);
    put(f.replacement(), "hidden", "visible collision", true);
    put(f.replacement(), "missing", "visible replacement for missing original", true);
    var adapter = adapter("source-a", f.alias());
    var original = new DocumentReference("source-a", f.original(), "same_id");
    addAlias(
        f.replacement(), f.alias()); // Rollover adds a new backing index, retaining the old one.
    assertEquals(
        "authoritative original", adapter.getDocument(original, false).orElseThrow().getText());
    // Establish that the excluded original really exists; only this fixture client bypasses the
    // alias.
    assertTrue(client.exists(e -> e.index(f.original()).id("hidden")).value());
    assertTrue(
        adapter
            .getDocument(new DocumentReference("source-a", f.original(), "hidden"), false)
            .isEmpty());
    assertEquals(
        "visible collision",
        adapter
            .getDocument(new DocumentReference("source-a", f.replacement(), "hidden"), false)
            .orElseThrow()
            .getText());
    assertTrue(
        adapter
            .getDocument(new DocumentReference("source-a", f.original(), "missing"), false)
            .isEmpty());
    // Remove only this test's alias membership, never an index or preexisting data.
    client
        .indices()
        .updateAliases(u -> u.actions(a -> a.remove(r -> r.index(f.original()).alias(f.alias()))));
    assertTrue(adapter.getDocument(original, false).isEmpty());
    assertEquals(
        "same-id replacement",
        adapter
            .getDocument(new DocumentReference("source-a", f.replacement(), "same_id"), false)
            .orElseThrow()
            .getText());
  }

  @Test
  void exactPerIndexQueryFiltersBeforePagingAndCountsOnlyEligibleReferences() throws Exception {
    Fixture f = fixture();
    addAlias(f.replacement(), f.alias());
    put(f.original(), "same_id", "eligible old", true);
    put(f.replacement(), "same_id", "collision must not leak", true);
    put(f.original(), "second", "eligible second", true);
    put(f.replacement(), "third", "eligible new", true);
    put(f.original(), "hidden", "filtered out", false);
    put(f.replacement(), "missing", "wrong index replacement", true);
    put(f.replacement(), "foreign", "wrong source", true);
    var adapter = adapter("source-a", f.alias());
    Set<DocumentReference> eligible =
        Set.of(
            new DocumentReference("source-a", f.original(), "same_id"),
            new DocumentReference("source-a", f.original(), "second"),
            new DocumentReference("source-a", f.replacement(), "third"));
    Set<DocumentReference> requested = new HashSet<>(eligible);
    requested.add(new DocumentReference("source-a", f.original(), "hidden"));
    requested.add(new DocumentReference("source-a", f.original(), "missing"));
    requested.add(new DocumentReference("source-b", f.replacement(), "foreign"));
    // Same public-client query shape as DocumentService#getDocumentsForReferences, not a backend
    // invocation.
    var idsByIndex =
        requested.stream()
            .filter(ref -> adapter.getConfig().getId().equals(ref.dataSourceId()))
            .collect(
                Collectors.groupingBy(
                    DocumentReference::index,
                    Collectors.mapping(DocumentReference::documentId, Collectors.toList())));
    var clauses =
        idsByIndex.entrySet().stream()
            .map(entry ->
                Query.of(q ->
                    q.bool(b ->
                        b.filter(v -> v.term(t -> t.field("_index").value(entry.getKey())))
                            .filter(v -> v.ids(i -> i.values(entry.getValue()))))))
            .toList();
    var query = Query.of(q -> q.bool(b -> b.should(clauses).minimumShouldMatch("1")));
    Set<DocumentReference> found = new HashSet<>();
    for (int page = 0; page < 4; page++) {
      var result = adapter.searchIndexedDocuments(query, page, false);
      assertEquals(3, result.getTotalElements());
      assertEquals(3, result.getTotalPages());
      assertEquals(page < 3 ? 1 : 0, result.getNumberOfElements());
      for (var hit : result) {
        assertTrue(eligible.contains(hit.reference()));
        assertTrue(found.add(hit.reference()), "No repeated hits across pages");
      }
    }
    assertEquals(eligible, found);
  }
}
