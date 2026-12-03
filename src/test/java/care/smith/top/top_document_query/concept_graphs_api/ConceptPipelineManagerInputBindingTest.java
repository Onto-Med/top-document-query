package care.smith.top.top_document_query.concept_graphs_api;

import static org.junit.jupiter.api.Assertions.*;

import care.smith.top.top_document_query.concept_graphs_api.model.*;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineResponseEntity;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineStatusEntity;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.json.JSONObject;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.client.ClientRequest;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

class ConceptPipelineManagerInputBindingTest {
  @TempDir File temporaryDirectory;

  @Test
  void jsonBindingIsInjectedExactlyWithoutMutatingCaller() {
    String dataSourceId = " source\\\"雪 ";
    String index = " idx\\path\n ";
    JSONObject source =
        new JSONObject()
            .put("document_server", new JSONObject().put("password", "secret"))
            .put("config", new JSONObject().put("data", new JSONObject()));
    String before = source.toString();

    JSONObject request =
        ConceptPipelineManager.buildServerJsonRequest(
            source, new ServerInputBinding(dataSourceId, index));

    assertEquals(before, source.toString());
    assertFalse(source.has("input"));
    assertEquals(dataSourceId, request.getJSONObject("input").getString("dataSourceId"));
    assertEquals(index, request.getJSONObject("input").getString("index"));
    assertEquals(dataSourceId, request.getJSONObject("document_server").getString("dataSourceId"));
    assertEquals(index, request.getJSONObject("document_server").getString("index"));
    assertEquals("secret", request.getJSONObject("document_server").getString("password"));
  }

  @Test
  void jsonBindingRejectsReservedAndConflictingFieldsBeforeTransport() {
    ServerInputBinding input = new ServerInputBinding("source", "index");
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ConceptPipelineManager.buildServerJsonRequest(
                new JSONObject()
                    .put("document_server", new JSONObject())
                    .put("config", new JSONObject().put("input", new JSONObject())),
                input));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ConceptPipelineManager.buildServerJsonRequest(
                new JSONObject()
                    .put("input", new JSONObject())
                    .put("document_server", new JSONObject()),
                input));
    assertThrows(
        IllegalArgumentException.class,
        () ->
            ConceptPipelineManager.buildServerJsonRequest(
                new JSONObject()
                    .put("document_server", new JSONObject().put("index", "different")),
                input));
  }

  @Test
  void multipartBuildersUseOnlyExplicitInputAndSourceParts() throws Exception {
    File documentServer = new File(temporaryDirectory, "document-server.yml");
    Files.writeString(documentServer.toPath(), "url: http://documents\npassword: secret\n");
    ServerInputBinding server = new ServerInputBinding(" source ", " index ");

    MultiValueMap<String, Object> serverParts =
        ConceptPipelineManager.buildServerMultipartParts(server, documentServer, null);
    assertEquals(java.util.Set.of("input", "document_server_config"), serverParts.keySet());
    HttpEntity<?> inputPart = (HttpEntity<?>) serverParts.getFirst("input");
    assertEquals(MediaType.APPLICATION_JSON, inputPart.getHeaders().getContentType());
    assertEquals("input.json", ((ByteArrayResource) inputPart.getBody()).getFilename());
    String inputJson =
        new String(
            ((ByteArrayResource) inputPart.getBody()).getByteArray(), StandardCharsets.UTF_8);
    assertEquals(
        java.util.Set.of("kind", "dataSourceId", "index"),
        new JSONObject(inputJson).keySet());
    HttpEntity<?> yamlPart = (HttpEntity<?>) serverParts.getFirst("document_server_config");
    String yaml =
        new String(((ByteArrayResource) yamlPart.getBody()).getByteArray(), StandardCharsets.UTF_8);
    java.util.Map<String, Object> parsedYaml =
        new ObjectMapper(new YAMLFactory())
            .readValue(yaml, new TypeReference<java.util.Map<String, Object>>() {});
    assertEquals(" source ", parsedYaml.get("dataSourceId"));
    assertEquals(" index ", parsedYaml.get("index"));
    assertEquals("secret", parsedYaml.get("password"));

    File zip = new File(temporaryDirectory, "documents.zip");
    Files.write(zip.toPath(), new byte[] {1, 2, 3});
    MultiValueMap<String, Object> zipParts =
        ConceptPipelineManager.buildZipMultipartParts(new FreshZipInput(), zip, null);
    assertEquals(java.util.Set.of("input", "data"), zipParts.keySet());
    assertFalse(zipParts.containsKey("document_server_config"));
    assertFalse(zipParts.containsKey("input_config"));
  }

  @Test
  void transportMapsUploadReferencesOnAcceptedResponse() throws Exception {
    AtomicReference<ClientRequest> captured = new AtomicReference<>();
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    manager.conceptGraphsApi =
        WebClient.builder()
            .exchangeFunction(
                request -> {
                  captured.set(request);
                  return Mono.just(
                      ClientResponse.create(HttpStatus.ACCEPTED)
                          .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                          .body(
                              "{\"name\":\"proc\",\"status\":[],\"uploadReferences\":[{\"uploadId\":\"up\",\"documentId\":\"doc\"}]}")
                          .build());
                })
            .build();

    PipelineResponseEntity response =
        manager.startPipeline(
            "proc",
            "en",
            true,
            false,
            new JSONObject().put("document_server", new JSONObject()),
            new ServerInputBinding("source", "index"));

    PipelineStatusEntity accepted = assertInstanceOf(PipelineStatusEntity.class, response);
    assertEquals("up", accepted.getUploadReferences()[0].uploadId());
    assertEquals("doc", accepted.getUploadReferences()[0].documentId());
    assertEquals(MediaType.APPLICATION_JSON, captured.get().headers().getContentType());
    assertEquals("/pipeline", captured.get().url().getPath());
  }

  @Test
  void mapsUploadReferencesOnStatisticsResponse() throws Exception {
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    manager.conceptGraphsApi =
        clientReturning(
            HttpStatus.OK,
            "{\"name\":\"proc\",\"numberOfGraphs\":0,\"conceptGraphs\":[],\"uploadReferences\":[]}",
            null);

    PipelineResponseEntity response =
        manager.startPipeline(
            "proc",
            "en",
            true,
            true,
            new JSONObject().put("document_server", new JSONObject()),
            new ServerInputBinding("source", "index"));

    ConceptGraphStatisticsEntity statistics =
        assertInstanceOf(ConceptGraphStatisticsEntity.class, response);
    assertArrayEquals(new UploadReference[0], statistics.getUploadReferences());
  }

  @Test
  void typedMultipartOverloadSendsMultipartRequest() throws Exception {
    File documentServer = new File(temporaryDirectory, "transport-documents.yml");
    Files.writeString(documentServer.toPath(), "url: http://documents\n");
    AtomicReference<ClientRequest> captured = new AtomicReference<>();
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    manager.conceptGraphsApi =
        clientReturning(
            HttpStatus.ACCEPTED,
            "{\"name\":\"proc\",\"status\":[],\"uploadReferences\":[]}",
            captured);

    manager.startPipeline(
        new ServerInputBinding("source", "index"),
        documentServer,
        null,
        null,
        "proc",
        "en",
        true,
        false);

    assertEquals(MediaType.MULTIPART_FORM_DATA, captured.get().headers().getContentType());
    assertEquals("/pipeline", captured.get().url().getPath());
  }

  @Test
  void languageDefaultsDecodeWithoutInputAndNeverRequestAStoredProcess() throws Exception {
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    AtomicReference<ClientRequest> captured = new AtomicReference<>();
    for (String language : new String[] {"en", "de"}) {
      // Same envelope as conf/pipeline-config_{en,de}.json: no stored input field.
      manager.conceptGraphsApi = clientReturning(HttpStatus.OK,
          "{\"name\":\"default\",\"language\":\"" + language
              + "\",\"config\":{\"data\":{\"language\":\"" + language
              + "\"},\"graph\":{}},\"document_server\":{},\"vectorstore_server\":{}}",
          captured);
      var defaults = manager.getDefaultPipelineConfiguration(language).orElseThrow();
      assertEquals(language, defaults.language());
      assertEquals(Map.of("language", language), defaults.config().get("data"));
      assertEquals("/pipeline/configuration", captured.get().url().getPath());
      assertEquals("default=true&language=" + language, captured.get().url().getQuery());
    }
    manager.getDefaultPipelineConfiguration(null);
    assertEquals("default=true&language=en", captured.get().url().getQuery());
  }

  @Test
  void storedConfigurationNeverFallsBackToDefaultsAndRejectsLegacyMissingInput() throws Exception {
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    AtomicReference<ClientRequest> captured = new AtomicReference<>();
    manager.conceptGraphsApi = clientReturning(HttpStatus.OK,
        "{\"name\":\"proc\",\"language\":\"en\",\"config\":{\"data\":{}}}", captured);
    assertTrue(manager.getStoredPipelineConfiguration(null, "en").isEmpty());
    assertTrue(manager.getStoredPipelineConfiguration(" ", "en").isEmpty());
    assertNull(captured.get());
    assertThrows(RuntimeException.class,
        () -> manager.getStoredPipelineConfiguration("Proc", "en"));
    assertEquals("process=proc&default=false&language=en", captured.get().url().getQuery());
  }

  @Test
  void typedStoredConfigurationUsesStrictBindingsAndNonStrictEnvelope() throws Exception {
    ConceptPipelineManager manager = new ConceptPipelineManager("http://unused.invalid");
    manager.conceptGraphsApi =
        clientReturning(
            HttpStatus.OK,
            "{\"name\":\"proc\",\"language\":\"en\",\"input\":{\"kind\":\"zip\",\"uploadId\":\"generated\"},\"config\":{\"data\":{}},\"future\":true}",
            null);
    StoredPipelineConfiguration stored =
        manager.getStoredPipelineConfiguration("proc", "en").orElseThrow();
    assertEquals("generated", ((StoredZipInputBinding) stored.input()).uploadId());

    manager.conceptGraphsApi =
        clientReturning(
            HttpStatus.OK,
            "{\"name\":\"proc\",\"language\":\"en\",\"input\":{\"kind\":\"server\",\"dataSourceId\":\"s\",\"index\":\"i\"},\"config\":{\"data\":{\"use_lemma\":false}}}",
            null);
    stored = manager.getStoredPipelineConfiguration("proc", "en").orElseThrow();
    assertEquals(new ServerInputBinding("s", "i"), stored.input());
    assertEquals(Map.of("use_lemma", false), stored.config().get("data"));

    manager.conceptGraphsApi =
        clientReturning(
            HttpStatus.OK,
            "{\"name\":\"proc\",\"language\":\"en\",\"input\":{\"kind\":\"server\",\"dataSourceId\":\"s\",\"index\":\"i\",\"extra\":true},\"config\":{}}",
            null);
    assertThrows(
        RuntimeException.class, () -> manager.getStoredPipelineConfiguration("proc", "en"));

    ObjectMapper mapper = new ObjectMapper();
    assertThrows(
        Exception.class,
        () ->
            mapper.readValue(
                "{\"language\":\"en\",\"input\":{\"kind\":\"zip\",\"uploadId\":\"u\"},\"config\":{}}",
                StoredPipelineConfiguration.class));
  }

  private static WebClient clientReturning(
      HttpStatus status, String body, AtomicReference<ClientRequest> captured) {
    return WebClient.builder()
        .exchangeFunction(
            request -> {
              if (captured != null) captured.set(request);
              return Mono.just(
                  ClientResponse.create(status)
                      .header(HttpHeaders.CONTENT_TYPE, MediaType.APPLICATION_JSON_VALUE)
                      .body(body)
                      .build());
            })
        .build();
  }
}
