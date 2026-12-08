package care.smith.top.top_document_query.concept_graphs_api;

import static org.junit.jupiter.api.Assertions.*;

import care.smith.top.top_document_query.adapter.DocumentReference;
import care.smith.top.top_document_query.concept_graphs_api.model.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class GraphProvenanceTest {
  private final ObjectMapper mapper = new ObjectMapper();
  private static final String SERVER =
      "\"reference\":{\"dataSourceId\":\"clinical\",\"index\":\"reports-7\",\"documentId\":\"es-918\"}";
  private static final String ZIP =
      "\"uploadReference\":{\"uploadId\":\"upload-1\",\"documentId\":\"entry-1\"}";

  private static String document(String provenance) {
    return "{\"id\":\"report-42\",\"offsets\":[[0,1],[2,5],[6,9]]"
        + (provenance.isEmpty() ? "" : "," + provenance)
        + "}";
  }

  private static String graph(String documents) {
    return "{\"adjacency\":[{\"id\":\"n1\",\"neighbors\":[{\"id\":\"n2\",\"weight\":0.75,\"significance\":0.25}]}],"
        + "\"nodes\":[{\"id\":\"n1\",\"label\":\"BOM \\ufeff / emoji 😀 / CRLF\\r\\n\",\"documents\":["
        + documents
        + "]}]}";
  }

  private JsonNode roundTrip(String json) throws Exception {
    return mapper.readTree(
        mapper.writeValueAsString(mapper.readValue(json, ConceptGraphEntity.class).toApiModel()));
  }

  @Test
  void pythonShapedGraphPreservesDistinctReferencesDisplayIdsAndAllExistingFields()
      throws Exception {
    String[] variants = {
      SERVER,
      SERVER.replace("clinical", "other-source"),
      SERVER.replace("reports-7", "reports-8"),
      SERVER.replace("es-918", "es-919")
    };
    String json =
        graph(
            String.join(
                ",",
                java.util.Arrays.stream(variants).map(GraphProvenanceTest::document).toList()));
    JsonNode input = mapper.readTree(json);
    JsonNode output = roundTrip(json);
    assertEquals(input.get("adjacency"), output.get("adjacency"));
    assertEquals(input.at("/nodes/0/id"), output.at("/nodes/0/id"));
    assertEquals(input.at("/nodes/0/label"), output.at("/nodes/0/label"));
    assertEquals(4, output.at("/nodes/0/documents").size());
    for (int i = 0; i < variants.length; i++) {
      JsonNode before = input.at("/nodes/0/documents/" + i);
      JsonNode after = output.at("/nodes/0/documents/" + i);
      assertEquals(before.get("id"), after.get("id"));
      assertEquals(before.get("reference"), after.get("reference"));
      // Code-point offsets for text containing BOM/emoji/newlines are opaque here.
      assertEquals(before.get("offsets"), after.get("offsets"));
      assertTrue(
          after.path("uploadReference").isMissingNode() || after.path("uploadReference").isNull());
    }
  }

  @Test
  void zipRoundTripsWithoutFabricatingServerReferenceAndOrderDoesNotMatter() throws Exception {
    for (String provenance : List.of(SERVER, ZIP)) {
      String normal = document(provenance);
      String reversed = "{" + provenance + ",\"offsets\":[[0,1],[2,5],[6,9]],\"id\":\"report-42\"}";
      assertEquals(roundTrip(graph(normal)), roundTrip(graph(reversed)));
    }
    JsonNode document = roundTrip(graph(document(ZIP))).at("/nodes/0/documents/0");
    assertEquals("upload-1", document.at("/uploadReference/uploadId").asText());
    assertEquals("entry-1", document.at("/uploadReference/documentId").asText());
    assertEquals("report-42", document.get("id").asText());
    assertEquals(mapper.readTree("[[0,1],[2,5],[6,9]]"), document.get("offsets"));
    assertTrue(document.path("reference").isMissingNode() || document.path("reference").isNull());
  }

  @Test
  void ingestionRejectsNeitherBothEmptyAndNullReferencesRegardlessOfOrder() {
    for (String invalid :
        List.of(
            "",
            "\"reference\":null",
            "\"uploadReference\":null",
            "\"reference\":{}",
            "\"uploadReference\":{}",
            SERVER + "," + ZIP,
            ZIP + "," + SERVER)) {
      assertThrows(
          JsonProcessingException.class,
          () -> mapper.readValue(graph(document(invalid)), ConceptGraphEntity.class),
          invalid);
    }
  }

  @Test
  void ingestionRejectsEachMissingNullEmptyOrBlankComponent() throws Exception {
    for (String provenance : List.of(SERVER, ZIP)) {
      ObjectNode valid = (ObjectNode) mapper.readTree("{" + provenance + "}");
      String variant = valid.fieldNames().next();
      for (String component :
          variant.equals("reference")
              ? List.of("dataSourceId", "index", "documentId")
              : List.of("uploadId", "documentId")) {
        for (String invalid : new String[] {null, "null", "\"\"", "\" \\t\\n\""}) {
          ObjectNode changed = valid.deepCopy();
          ObjectNode reference = (ObjectNode) changed.get(variant);
          if (invalid == null) reference.remove(component);
          else reference.set(component, mapper.readTree(invalid));
          String json =
              document(
                  mapper
                      .writeValueAsString(changed)
                      .substring(1, mapper.writeValueAsString(changed).length() - 1));
          assertThrows(
              JsonProcessingException.class,
              () -> mapper.readValue(json, PhraseDocumentObject.class),
              json);
        }
      }
    }
  }

  @Test
  void programmaticMappingRejectsMissingAndBothProvenanceAndPreservesValidReferences()
      throws Exception {
    ConceptGraphEntity graph = mapper.readValue(graph(document(SERVER)), ConceptGraphEntity.class);
    PhraseDocumentObject document = new PhraseDocumentObject();
    document.setId("display");
    document.setOffsets(List.<Integer[]>of(new Integer[] {3, 8}));
    graph.getNodes()[0].setDocuments(new PhraseDocumentObject[] {document});
    assertThrows(IllegalArgumentException.class, graph::toApiModel);
    document.setReference(new DocumentReference("s", "i", "d"));
    assertEquals(
        "d",
        graph
            .toApiModel()
            .getNodes()
            .getFirst()
            .getDocuments()
            .getFirst()
            .getReference()
            .getDocumentId());
    document.setUploadReference(new UploadReference("u", "e"));
    assertThrows(IllegalArgumentException.class, graph::toApiModel);
    document.setReference(null);
    assertEquals(
        "e",
        graph
            .toApiModel()
            .getNodes()
            .getFirst()
            .getDocuments()
            .getFirst()
            .getUploadReference()
            .getDocumentId());
  }

  @Test
  void programmaticReferencesRejectEveryInvalidComponent() {
    for (String invalid : new String[] {null, "", " \t\n"}) {
      assertThrows(IllegalArgumentException.class, () -> new DocumentReference(invalid, "i", "d"));
      assertThrows(IllegalArgumentException.class, () -> new DocumentReference("s", invalid, "d"));
      assertThrows(IllegalArgumentException.class, () -> new DocumentReference("s", "i", invalid));
      assertThrows(IllegalArgumentException.class, () -> new UploadReference(invalid, "d"));
      assertThrows(IllegalArgumentException.class, () -> new UploadReference("u", invalid));
    }
  }

  @Test
  void graphTransportRejectsMalformedProvenanceRatherThanReturningEmptyGraph() throws Exception {
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    for (String provenance : List.of("", SERVER + "," + ZIP, "\"reference\":{}")) {
      manager.conceptGraphsApi =
          WebClient.builder()
              .exchangeFunction(request ->
                  Mono.just(
                      ClientResponse.create(HttpStatus.OK)
                          .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                          .body(graph(document(provenance)))
                          .build()))
              .build();
      assertThrows(RuntimeException.class, () -> manager.getGraphForIdAndProcess("g", "proc"));
    }
  }
}
