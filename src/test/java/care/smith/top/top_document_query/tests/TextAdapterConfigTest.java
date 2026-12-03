package care.smith.top.top_document_query.tests;

import static org.junit.jupiter.api.Assertions.*;

import care.smith.top.top_document_query.adapter.config.Connection;
import care.smith.top.top_document_query.adapter.config.TextAdapterConfig;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class TextAdapterConfigTest {
  @TempDir Path directory;

  private TextAdapterConfig load(String yaml) throws IOException {
    Path file = directory.resolve("adapter.yml");
    Files.writeString(file, yaml);
    return TextAdapterConfig.getInstance(file.toString());
  }

  private String v2(String source) {
    return "configVersion: 2\nconnection:\n  endpoints: [https://localhost:9201, http://localhost:9202]\nsource:\n"
        + source;
  }

  @Test
  void optionalTitleLoadsWithoutChangingIdInBothFormats() throws IOException {
    for (String base :
        List.of("connection: {url: 'http://localhost', port: 9200}\n",
            v2("  indices: [one]\n"))) {
      String yaml = base + "id: Stable_Source-ID\n";
      assertNull(load(yaml).getTitle());
      assertNull(load(yaml + "title: null\n").getTitle());
      for (String title : List.of("", "   ", "  Readable source  ")) {
        TextAdapterConfig config = load(yaml + "title: '" + title + "'\n");
        assertEquals("Stable_Source-ID", config.getId());
        assertEquals(title, config.getTitle());
      }
      assertThrows(IllegalArgumentException.class,
          () -> load(yaml + "title: Readable source\ntitel: unknown\n"));
    }
  }

  @Test
  void exampleV2LoadsWithLegacyAccessors() throws Exception {
    Path file = Path.of(getClass().getResource("/config/Example_Adapter_v2.yml").toURI());
    TextAdapterConfig config = TextAdapterConfig.getInstance(file.toString());
    assertEquals(2, config.getConfigVersion());
    assertArrayEquals(new String[] {"test_documents"}, config.getIndex());
    assertArrayEquals(new String[] {"text"}, config.getField());
    assertEquals(30, config.getBatchSize());
    assertEquals(Map.of("text", "content"), config.getReplaceFields());
    assertEquals("label", config.getLabelKey());
    assertEquals("id", config.getOtherId());
    assertEquals(
        List.of("http://localhost:9201", "http://192.168.48.111:9201"),
        config.getConnection().getEndpoints());
    assertEquals("http://localhost", config.getConceptGraph().getConnection().getUrl());
    assertEquals("5000", config.getConceptGraph().getConnection().getPort());
    assertEquals(
        List.of("http://localhost:5000", "http://192.168.48.111:5000"),
        config.getConceptGraph().getConnection().getEndpoints());
    assertEquals("8882", config.getVectorStore().getConnection().getPort());
    assertEquals(
        List.of("http://localhost:8882", "http://192.168.48.111:8882"),
        config.getVectorStore().getConnection().getEndpoints());
  }

  @Test
  void legacyExamplesStillLoad() throws Exception {
    for (String name : List.of("Example_Adapter.yml", "Example_Adapter_Local.yml")) {
      TextAdapterConfig config =
          TextAdapterConfig.getInstance(
              Path.of(getClass().getResource("/config/" + name).toURI()).toString());
      assertEquals(1, config.getConfigVersion());
      assertEquals(2, config.getConnection().getEndpoints().size());
    }
  }

  @Test
  void defaultsAndOptionalServices() throws IOException {
    TextAdapterConfig config = load(v2("  indices: [one, two, .hidden]\n"));
    assertArrayEquals(new String[] {"one", "two", ".hidden"}, config.getIndex());
    assertEquals(30, config.getBatchSize());
    assertArrayEquals(new String[] {"text"}, config.getField());
    assertNull(config.getConceptGraph());
    assertNull(config.getVectorStore());
    assertEquals("https://localhost", config.getConnection().getUrl());
    assertEquals("http://localhost", config.getConnection().getAlternateUrl());
    assertEquals("9201", config.getConnection().getPort());
  }

  @Test
  void nestedSettingsOverrideDefaults() throws IOException {
    TextAdapterConfig config =
        load(
            v2("  indices: [one]\n  batchSize: 5\n")
                + """
                search:
                  fields: [body, title]
                pipeline:
                  documentMapping:
                    renameFields: {body: content}
                    labelField: category
                    idField: external_id
                queryExpansion:
                  enabled: true
                """);
    assertEquals(5, config.getBatchSize());
    assertArrayEquals(new String[] {"body", "title"}, config.getField());
    assertEquals(Map.of("body", "content"), config.getReplaceFields());
    assertEquals("category", config.getLabelKey());
    assertEquals("external_id", config.getOtherId());
    assertNotNull(config.getQueryExpansion());
    assertTrue(config.getQueryExpansion().isEnabled());
  }

  @Test
  void serviceEndpointsPreserveOrderSchemesAndIndependentPorts() throws IOException {
    List<String> expected =
        List.of(
            "https://primary.example:5000",
            "http://fallback.example:5001",
            "https://third.example");
    TextAdapterConfig config =
        load(
            v2("  indices: [one]\n")
                + """
                services:
                  conceptGraph:
                    endpoints: [https://primary.example:5000, http://fallback.example:5001, https://third.example]
                  vectorStore:
                    endpoints: [https://primary.example:5000, http://fallback.example:5001, https://third.example]
                """);
    for (Connection connection :
        List.of(
            config.getConceptGraph().getConnection(), config.getVectorStore().getConnection())) {
      assertEquals(expected, connection.getEndpoints());
      assertEquals("https://primary.example", connection.getUrl());
      assertEquals("http://fallback.example", connection.getAlternateUrl());
      assertEquals("5000", connection.getPort());
    }
  }

  @Test
  void malformedServiceEndpointsFailFast() {
    for (String service : List.of("conceptGraph", "vectorStore")) {
      for (String settings :
          List.of(
              "{}",
              "{endpoints: null}",
              "{endpoints: []}",
              "{endpoints: ['http://localhost:5000', 'http://localhost:5000']}",
              "{endpoints: ['localhost:5000']}",
              "{endpoints: ['http://localhost/path']}",
              "{endpoints: [' ']}",
              "{endpoint: 'http://localhost:5000'}",
              "{endpoints: ['http://localhost:5000'], endpoint: 'http://localhost:5001'}")) {
        String yaml = v2("  indices: [one]\n") + "services: {" + service + ": " + settings + "}\n";
        assertThrows(IllegalArgumentException.class, () -> load(yaml), yaml);
      }
    }
  }

  @Test
  void malformedAmbiguousAndUnknownSettingsFailFast() {
    for (String yaml :
        List.of(
            "configVersion: 3\n",
            "configVersion: 2.5\n",
            "[]",
            v2("  indices: []\n"),
            v2("  indices: [one, one]\n"),
            v2("  indices: [One]\n"),
            v2("  indices: ['*']\n"),
            v2("  indices: ['.']\n"),
            v2("  indices: ['..']\n"),
            v2("  indices: [one]\n  batchSize: 0\n"),
            v2("  indices: [one]\n") + "field: [text]\n",
            v2("  indices: [one]\n") + "search: {fileds: [text]}\n",
            v2("  indices: [one]\n") + "id: one\nid: two\n",
            v2("  indices: [one]\n") + "services: {conceptGraph: {}}\n",
            "configVersion: 2\nconnection: {url: 'http://localhost', endpoints: ['http://localhost:9200']}\nsource: {indices: [one]}\n",
            "connection: {endpoints: ['http://localhost:9200']}\n")) {
      assertThrows(IllegalArgumentException.class, () -> load(yaml), yaml);
    }
    assertThrows(
        IllegalArgumentException.class,
        () -> TextAdapterConfig.getInstance(directory.resolve("missing.yml").toString()));
  }

  @Test
  void endpointValidationPreservesSchemeAndPerEndpointPorts() {
    Connection connection = new Connection();
    connection.setEndpoints(
        List.of("https://localhost", "http://localhost:9202", "http://[::1]:9203"));
    connection.validate();
    assertEquals("443", connection.getPort());
    assertEquals("http://[::1]:9203", connection.getEndpoints().getLast());
    assertThrows(
        UnsupportedOperationException.class, () -> connection.getEndpoints().add("http://other"));
    for (String endpoint :
        List.of(
            "localhost:9200",
            "ftp://localhost",
            "https://localhost:0",
            "https://localhost:65536",
            "https://localhost/path",
            "https://user:password@localhost",
            "https://localhost?q=x",
            "https://localhost#fragment")) {
      assertThrows(IllegalArgumentException.class, () -> Connection.validateEndpoint(endpoint));
    }
  }
}
