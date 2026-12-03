package care.smith.top.top_document_query.concept_graphs_api;

import care.smith.top.model.*;
import care.smith.top.top_document_query.concept_graphs_api.model.*;
import care.smith.top.top_document_query.concept_graphs_api.model.api_method.ApiGraphMethod;
import care.smith.top.top_document_query.concept_graphs_api.model.api_method.ApiPipelineMethod;
import care.smith.top.top_document_query.concept_graphs_api.model.api_method.ApiProcessMethod;
import care.smith.top.top_document_query.concept_graphs_api.model.api_method.ApiStatus;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineFailEntity;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineFailWithExplicit;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineResponseEntity;
import care.smith.top.top_document_query.concept_graphs_api.model.pipeline_response.PipelineStatusEntity;
import care.smith.top.top_document_query.util.NLPUtils;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.dataformat.yaml.YAMLFactory;
import jakarta.annotation.Nonnull;
import jakarta.annotation.Nullable;
import java.io.File;
import java.io.IOException;
import java.net.MalformedURLException;
import java.net.URISyntaxException;
import java.util.*;
import java.util.function.Function;
import java.util.logging.Logger;
import java.util.stream.Collectors;
import org.apache.commons.lang3.ArrayUtils;
import org.json.JSONObject;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.reactive.function.BodyInserters;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import reactor.core.publisher.Mono;

/**
 * A concept pipeline manager provides methods to view, start and delete concept cluster pipelines.
 *
 * <p>Each pipeline consists of two steps, one for generating concept graphs from a document source,
 * and one for extracting relevant clusters from these graphs.
 */
public class ConceptPipelineManager extends AbstractExternalManager {

  private static final Logger LOGGER = Logger.getLogger(ConceptPipelineManager.class.getName());
  private static final ObjectMapper YAML_MAPPER = new ObjectMapper(new YAMLFactory());

  public ConceptPipelineManager(String conceptGraphApiEndpoint)
      throws MalformedURLException, URISyntaxException {
    super(conceptGraphApiEndpoint, LOGGER);
  }

  public ConceptPipelineManager(String conceptGraphApiEndpoint, int memorySize)
      throws MalformedURLException, URISyntaxException {
    super(conceptGraphApiEndpoint, memorySize, LOGGER);
  }

  /**
   * Get number of pipelines, including running, completed and failed once.
   *
   * @return Number of pipelines.
   */
  public long count() {
    return getAllStoredProcesses().size();
  }

  /**
   * Start a new concept pipeline with the given {@code processName}. You should at least specify a
   * {@code data} file or {@code configs} to access a remote Elasticsearch server with text
   * documents that will be processed by the pipeline.
   *
   * @param data An optional ZIP file of text documents.
   * @param configs Additional configurations for the text processing. For instance, a remote
   *     Elasticsearch container can be specified here.
   * @param labels An optional text file containing relevant labels that will be used to process the
   *     text documents.
   * @param processName Name of the process scheduled with the pipeline.
   * @param language Determines the pretrained text modules that will be used to process the text
   *     documents (available languages are 'de' and 'en').
   * @param skipPresent If a process with the given name already exists, the completed steps will be
   *     skipped and the pipeline will pick up where it left off.
   * @param returnStatistics Whether the function should return statistics about the pipeline.
   *     Setting this parameter to {@code true} forces the function to wait for the pipeline to
   *     finish.
   * @return A {@link PipelineResponseEntity} containing minimal information about the pipeline or
   *     detailed statistics.
   */
  public PipelineResponseEntity startPipeline(
      @Nullable File data,
      @Nullable Map<String, File> configs,
      @Nullable File labels,
      @Nonnull String processName,
      @Nullable String language,
      @Nullable Boolean skipPresent,
      @Nullable Boolean returnStatistics) {
    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    if (data != null) {
      parts.add("data", new FileSystemResource(data));
    }
    return callApi(labels, processName, language, skipPresent, returnStatistics, configs, parts);
  }

  /**
   * Start a new concept pipeline with the given {@code jsonBody}. 'name' and 'language' values
   * provided therein take precedence over {@code processName} and {@code language}.
   *
   * @param processName Name of the process scheduled with the pipeline.
   * @param language Determines the pretrained text modules that will be used to process the text
   *     documents (available languages are 'de' and 'en').
   * @param skipPresent If a process with the given name already exists, the completed steps will be
   *     skipped and the pipeline will pick up where it left off.
   * @param returnStatistics Whether the function should return statistics about the pipeline.
   *     Setting this parameter to {@code true} forces the function to wait for the pipeline to
   *     finish.
   * @return A {@link PipelineResponseEntity} containing minimal information about the pipeline or
   *     detailed statistics.
   */
  public PipelineResponseEntity startPipeline(
      @Nonnull String processName,
      @Nullable String language,
      @Nullable Boolean skipPresent,
      @Nullable Boolean returnStatistics,
      @Nonnull JSONObject jsonBody) {
    return callApiWithJson(processName, language, skipPresent, returnStatistics, jsonBody);
  }

  /** Start a JSON pipeline using an explicit server input binding. */
  public PipelineResponseEntity startPipeline(
      @Nonnull String processName,
      @Nullable String language,
      @Nullable Boolean skipPresent,
      @Nullable Boolean returnStatistics,
      @Nonnull JSONObject jsonBody,
      @Nonnull ServerInputBinding input) {
    return callApiWithJson(
        processName,
        language,
        skipPresent,
        returnStatistics,
        buildServerJsonRequest(jsonBody, input));
  }

  /** Start a multipart pipeline reading documents from a configured document server. */
  public PipelineResponseEntity startPipeline(
      @Nonnull ServerInputBinding input,
      @Nonnull File documentServerConfiguration,
      @Nullable PipelineMultipartConfigurations configurations,
      @Nullable File labels,
      @Nonnull String processName,
      @Nullable String language,
      @Nullable Boolean skipPresent,
      @Nullable Boolean returnStatistics) {
    MultiValueMap<String, Object> parts =
        buildServerMultipartParts(input, documentServerConfiguration, configurations);
    return callTypedMultipart(
        labels, processName, language, skipPresent, returnStatistics, parts);
  }

  /** Start a multipart pipeline from a fresh ZIP. */
  public PipelineResponseEntity startPipeline(
      @Nonnull FreshZipInput input,
      @Nonnull File data,
      @Nullable PipelineMultipartConfigurations configurations,
      @Nullable File labels,
      @Nonnull String processName,
      @Nullable String language,
      @Nullable Boolean skipPresent,
      @Nullable Boolean returnStatistics) {
    MultiValueMap<String, Object> parts = buildZipMultipartParts(input, data, configurations);
    return callTypedMultipart(
        labels, processName, language, skipPresent, returnStatistics, parts);
  }

  /**
   * @param processName Name of the pipeline/process for which the configuration should be gotten;
   *     if null a default configuration will be returned (if there is one declared in the
   *     concept-graphs-api).
   * @return An optional {@link JSONObject}.
   */
  public Optional<String> getPipelineConfiguration(
      @Nullable String processName, @Nullable String language) {
    boolean defaultConfig;
    String lang = Objects.requireNonNullElse(language, "en");
    if (processName != null) {
      processName = NLPUtils.stringConformity(processName);
      defaultConfig = false;
    } else {
      processName = "default";
      defaultConfig = true;
    }

    try {
      String finalProcessName = processName;
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiPipelineMethod.CONFIG.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .queryParam("default", defaultConfig)
                      .queryParam("language", lang)
                      .build())
              .retrieve()
              .bodyToMono(String.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  /** Return language-specific editing defaults, which have no persisted input binding. */
  public Optional<DefaultPipelineConfiguration> getDefaultPipelineConfiguration(
      @Nullable String language) {
    String lang = Objects.requireNonNullElse(language, "en");
    try {
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiPipelineMethod.CONFIG.getEndpoint())
                      .queryParam("default", true)
                      .queryParam("language", lang)
                      .build())
              .retrieve()
              .bodyToMono(DefaultPipelineConfiguration.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  /** Return a stored pipeline configuration with its durable typed input binding. */
  public Optional<StoredPipelineConfiguration> getStoredPipelineConfiguration(
      @Nullable String processName, @Nullable String language) {
    if (processName == null || processName.isBlank()) return Optional.empty();
    String finalProcessName = NLPUtils.stringConformity(processName);
    String lang = Objects.requireNonNullElse(language, "en");
    try {
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiPipelineMethod.CONFIG.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .queryParam("default", false)
                      .queryParam("language", lang)
                      .build())
              .retrieve()
              .bodyToMono(StoredPipelineConfiguration.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  /**
   * Get graphs that were constructed by the specified pipeline. You can optionally filter the
   * graphs by their ID.
   *
   * @param processName Name of the process to retrieve the graphs from.
   * @param graphIds Optional list of graph IDs to filter by.
   * @return {@link Map} of available concept graphs for the given {@code pipelineName}. The map
   *     contains graph IDs as keys.
   */
  public Map<String, ConceptGraphEntity> getConceptGraphs(
      String processName, @Nullable List<String> graphIds) {
    List<String> ids;
    String finalProcessName = NLPUtils.stringConformity(processName);
    if (graphIds == null || graphIds.isEmpty()) {
      ids =
          getGraphStatisticsForProcess(finalProcessName)
              .map(conceptGraphStatisticsEntity ->
                  Arrays.stream(conceptGraphStatisticsEntity.getConceptGraphs())
                      .map(GraphStatsEntity::getId)
                      .collect(Collectors.toList()))
              .orElseGet(ArrayList::new);
    } else {
      ids = new ArrayList<>(graphIds);
    }
    HashMap<String, ConceptGraphEntity> result = new HashMap<>();
    ids.forEach(id ->
        getGraphForIdAndProcess(id, finalProcessName).ifPresent(graph -> result.put(id, graph)));
    return result;
  }

  /**
   * Get a list of all processes previously scheduled to process text documents.
   *
   * @return List of processes.
   */
  public List<ConceptGraphPipeline> getAllStoredProcesses() {
    ProcessOverviewEntity processOverviewEntity = null;
    try {
      processOverviewEntity =
          conceptGraphsApi
              .get()
              .uri(uriBuilder -> uriBuilder.path(ApiProcessMethod.ALL.getEndpoint()).build())
              .retrieve()
              .bodyToMono(ProcessOverviewEntity.class)
              .block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
    }
    List<ConceptGraphPipeline> conceptGraphPipelines =
        (processOverviewEntity != null ? processOverviewEntity.toApiModel() : new ArrayList<>());
    conceptGraphPipelines.forEach(conceptGraphPipeline -> {
      if (conceptGraphPipeline.getSteps().stream()
          .anyMatch(step -> step.getStatus().equals(ConceptGraphPipelineStatusEnum.STOPPED))) {
        conceptGraphPipeline.setStatus(PipelineResponseStatus.STOPPED);
        return;
      }
      conceptGraphPipeline.getSteps().stream()
          .filter(step -> step.getName().equals(ConceptGraphPipelineStepsEnum.GRAPH))
          .forEach(step -> {
            if (step.getStatus().equals(ConceptGraphPipelineStatusEnum.FINISHED)) {
              conceptGraphPipeline.setStatus(PipelineResponseStatus.SUCCESSFUL);
            } else if (step.getStatus().equals(ConceptGraphPipelineStatusEnum.RUNNING)
                || step.getStatus().equals(ConceptGraphPipelineStatusEnum.STARTED)) {
              conceptGraphPipeline.setStatus(PipelineResponseStatus.RUNNING);
            } else if (step.getStatus().equals(ConceptGraphPipelineStatusEnum.STOPPED)) {
              conceptGraphPipeline.setStatus(PipelineResponseStatus.STOPPED);
            } else if (step.getStatus().equals(ConceptGraphPipelineStatusEnum.ABORTED)) {
              conceptGraphPipeline.setStatus(PipelineResponseStatus.FAILED);
            } else {
              conceptGraphPipeline.setStatus(PipelineResponseStatus.FAILED);
            }
          });
    });
    return conceptGraphPipelines;
  }

  /**
   * Stops a process by its id; can only stop a process after its currently running step is
   * finished.
   *
   * @param processId The id of the process.
   * @return The server message as {@link String}.
   */
  public String stopPipeline(String processId) {
    String finalProcessId = NLPUtils.stringConformity(processId);
    try {
      return conceptGraphsApi
          .get()
          .uri(uriBuilder ->
              uriBuilder.path(ApiProcessMethod.STOP.getEndpoint(finalProcessId)).build())
          .exchangeToMono(response -> response.bodyToMono(String.class))
          .block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
    }
    return "Something went wrong; check the `concept-graphs-api` logs.";
  }

  /**
   * Deletes a process by its id. A process that is running will be stopped first before deletion.
   *
   * @param processId The id of the process.
   * @return The server message as {@link String}.
   */
  public String deleteProcess(String processId) {
    String finalProcessId = NLPUtils.stringConformity(processId);
    try {
      return conceptGraphsApi
          .delete()
          .uri(uriBuilder ->
              uriBuilder.path(ApiProcessMethod.DELETE.getEndpoint(finalProcessId)).build())
          .exchangeToMono(response -> {
            if (ArrayUtils.contains(
                new int[] {HttpStatus.OK.value(), HttpStatus.NOT_FOUND.value()},
                response.statusCode().value())) {
              return response.bodyToMono(String.class);
            }
            return Mono.just(
                "Http Status of concept graphs pipeline could not be evaluated. See its logs.");
          })
          .block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
    }
    return "Something went wrong; check the `concept-graphs-api` logs.";
  }

  /**
   * Get a single graph from a process with the specified {@code graphId}
   *
   * @param graphId Graph ID to filter by.
   * @param processName Process name to filter by.
   * @return {@link Optional} containing the graph, if there is any.
   */
  public Optional<ConceptGraphEntity> getGraphForIdAndProcess(String graphId, String processName) {
    String finalProcessName = NLPUtils.stringConformity(processName);
    try {
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiGraphMethod.GRAPH.getEndpoint(graphId))
                      .queryParam("process", finalProcessName)
                      .build())
              .retrieve()
              .bodyToMono(ConceptGraphEntity.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  /**
   * Get statistics about the graphs that where constructed by a process.
   *
   * @param processName Name of the process.
   * @return {@link Optional} containing the graph statistics of a process with the given name if
   *     exists.
   */
  public Optional<ConceptGraphStatisticsEntity> getGraphStatisticsForProcess(String processName) {
    String finalProcessName = NLPUtils.stringConformity(processName);
    try {
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiGraphMethod.STATISTICS.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .build())
              .retrieve()
              .bodyToMono(ConceptGraphStatisticsEntity.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  /**
   * Gets the status of a specific pipeline and its sub steps
   *
   * @param processName Name of the process
   * @return {@link Optional} containing the status of a pipeline with the given name if exists.
   */
  public Optional<PipelineStatusEntity> getStatusOfProcess(String processName) {
    String finalProcessName = NLPUtils.stringConformity(processName);
    try {
      return Optional.ofNullable(
          conceptGraphsApi
              .get()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiStatus.SELF.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .build())
              .retrieve()
              .bodyToMono(PipelineStatusEntity.class)
              .block());
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return Optional.empty();
    }
  }

  static JSONObject buildServerJsonRequest(JSONObject source, ServerInputBinding input) {
    Objects.requireNonNull(source, "jsonBody");
    Objects.requireNonNull(input, "input");
    if (source.has("input")) {
      throw new IllegalArgumentException("Top-level input is reserved for the typed binding");
    }
    JSONObject copy = new JSONObject(source.toString());
    JSONObject config = copy.optJSONObject("config");
    if (config != null && config.has("input")) {
      throw new IllegalArgumentException("config.input is reserved");
    }
    if (copy.has("config") && config == null) {
      throw new IllegalArgumentException("config must be a JSON object");
    }
    JSONObject documentServer = copy.optJSONObject("document_server");
    if (documentServer == null) {
      throw new IllegalArgumentException("Server input requires document_server");
    }
    applyExactDuplicate(documentServer, "dataSourceId", input.dataSourceId());
    applyExactDuplicate(documentServer, "index", input.index());
    copy.put(
        "input",
        new JSONObject()
            .put("kind", input.kind())
            .put("dataSourceId", input.dataSourceId())
            .put("index", input.index()));
    return copy;
  }

  private static void applyExactDuplicate(JSONObject target, String field, String value) {
    if (target.has(field) && !value.equals(target.opt(field))) {
      throw new IllegalArgumentException(
          "document_server." + field + " must exactly match input." + field);
    }
    target.put(field, value);
  }

  private static byte[] applyServerBinding(File yaml, ServerInputBinding input) {
    Objects.requireNonNull(yaml, "documentServerConfiguration");
    try {
      Map<String, Object> documentServer =
          YAML_MAPPER.readValue(yaml, new TypeReference<Map<String, Object>>() {});
      if (documentServer == null) {
        throw new IllegalArgumentException("document_server must be an object");
      }
      applyExactDuplicate(documentServer, "dataSourceId", input.dataSourceId());
      applyExactDuplicate(documentServer, "index", input.index());
      return YAML_MAPPER.writeValueAsBytes(documentServer);
    } catch (IOException e) {
      throw new IllegalArgumentException("Invalid document_server_config YAML", e);
    }
  }

  private static void applyExactDuplicate(Map<String, Object> target, String field, String value) {
    if (target.containsKey(field) && !value.equals(target.get(field))) {
      throw new IllegalArgumentException(
          "document_server." + field + " must exactly match input." + field);
    }
    target.put(field, value);
  }

  static MultiValueMap<String, Object> buildServerMultipartParts(
      ServerInputBinding input,
      File documentServerConfiguration,
      PipelineMultipartConfigurations configurations) {
    MultiValueMap<String, Object> parts = inputPart(input);
    parts.add(
        "document_server_config",
        yamlPart(
            applyServerBinding(documentServerConfiguration, input),
            documentServerConfiguration.getName()));
    addConfigurationParts(parts, configurations);
    return parts;
  }

  static MultiValueMap<String, Object> buildZipMultipartParts(
      FreshZipInput input, File data, PipelineMultipartConfigurations configurations) {
    MultiValueMap<String, Object> parts = inputPart(input);
    parts.add("data", new FileSystemResource(Objects.requireNonNull(data, "data")));
    addConfigurationParts(parts, configurations);
    return parts;
  }

  private static MultiValueMap<String, Object> inputPart(Object input) {
    Objects.requireNonNull(input, "input");
    JSONObject value;
    if (input instanceof ServerInputBinding server) {
      value =
          new JSONObject()
              .put("kind", server.kind())
              .put("dataSourceId", server.dataSourceId())
              .put("index", server.index());
    } else if (input instanceof FreshZipInput zip) {
      value = new JSONObject().put("kind", zip.kind());
    } else {
      throw new IllegalArgumentException("Unsupported input binding");
    }
    MultiValueMap<String, Object> parts = new LinkedMultiValueMap<>();
    parts.add(
        "input",
        jsonPart(
            value.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8), "input.json"));
    return parts;
  }

  private static HttpEntity<ByteArrayResource> jsonPart(byte[] bytes, String filename) {
    HttpHeaders headers = new HttpHeaders();
    headers.setContentType(MediaType.APPLICATION_JSON);
    return new HttpEntity<>(new NamedByteArrayResource(bytes, filename), headers);
  }

  private static HttpEntity<ByteArrayResource> yamlPart(byte[] bytes, String filename) {
    return new HttpEntity<>(new NamedByteArrayResource(bytes, filename));
  }

  private static void addConfigurationParts(
      MultiValueMap<String, Object> parts, PipelineMultipartConfigurations configurations) {
    if (configurations == null) return;
    addFilePart(parts, "vectorstore_server_config", configurations.vectorstoreServer());
    addFilePart(parts, "data_config", configurations.data());
    addFilePart(parts, "embedding_config", configurations.embedding());
    addFilePart(parts, "clustering_config", configurations.clustering());
    addFilePart(parts, "graph_config", configurations.graph());
  }

  private static void addFilePart(MultiValueMap<String, Object> parts, String name, File file) {
    if (file != null) parts.add(name, new FileSystemResource(file));
  }

  private PipelineResponseEntity callTypedMultipart(
      File labels,
      String processName,
      String language,
      Boolean skipPresent,
      Boolean returnStatistics,
      MultiValueMap<String, Object> parts) {
    if (labels != null) parts.add("labels", new FileSystemResource(labels));
    String finalProcessName = NLPUtils.stringConformity(processName);
    try {
      return conceptGraphsApi
          .post()
          .uri(uriBuilder ->
              uriBuilder
                  .path(ApiPipelineMethod.INITIALIZE.getEndpoint())
                  .queryParam("process", finalProcessName)
                  .queryParam("lang", language == null ? "en" : language)
                  .queryParam("skip_present", skipPresent == null || skipPresent)
                  .queryParam("return_statistics", returnStatistics != null && returnStatistics)
                  .build())
          .contentType(MediaType.MULTIPART_FORM_DATA)
          .body(BodyInserters.fromMultipartData(parts))
          .exchangeToMono(responseToPipelineResponse)
          .block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return null;
    }
  }

  private static final class NamedByteArrayResource extends ByteArrayResource {
    private final String filename;

    private NamedByteArrayResource(byte[] bytes, String filename) {
      super(bytes);
      this.filename = filename;
    }

    @Override
    public String getFilename() {
      return filename;
    }
  }

  private PipelineResponseEntity callApi(
      File labels,
      String processName,
      String language,
      Boolean skipPresent,
      Boolean returnStatistics,
      Map<String, File> configs,
      MultiValueMap<String, Object> parts) {
    String finalProcessName = NLPUtils.stringConformity(processName);
    if (labels != null) parts.add("labels", new FileSystemResource(labels));
    if (configs != null && !configs.isEmpty())
      configs.forEach((name, file) -> parts.add(name + "_config", new FileSystemResource(file)));
    try {
      Mono<PipelineResponseEntity> apiResponse =
          conceptGraphsApi
              .post()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiPipelineMethod.INITIALIZE.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .queryParam("lang", language == null ? "en" : language)
                      .queryParam("skip_present", skipPresent == null || skipPresent)
                      .queryParam("return_statistics", returnStatistics != null && returnStatistics)
                      .build())
              .body(BodyInserters.fromMultipartData(parts))
              .exchangeToMono(responseToPipelineResponse);
      return apiResponse.block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return null;
    }
  }

  private PipelineResponseEntity callApiWithJson(
      String processName,
      String language,
      Boolean skipPresent,
      Boolean returnStatistics,
      JSONObject jsonBody) {
    String finalProcessName = NLPUtils.stringConformity(processName);
    try {
      Mono<PipelineResponseEntity> apiResponse =
          conceptGraphsApi
              .post()
              .uri(uriBuilder ->
                  uriBuilder
                      .path(ApiPipelineMethod.INITIALIZE.getEndpoint())
                      .queryParam("process", finalProcessName)
                      .queryParam("lang", language == null ? "en" : language)
                      .queryParam("skip_present", skipPresent == null || skipPresent)
                      .queryParam("return_statistics", returnStatistics != null && returnStatistics)
                      .build())
              .contentType(MediaType.APPLICATION_JSON)
              .bodyValue(jsonBody.toString())
              .exchangeToMono(responseToPipelineResponse);
      return apiResponse.block();
    } catch (WebClientResponseException e) {
      LOGGER.warning(e.getResponseBodyAsString() + " -- " + e.getMessage());
      return null;
    }
  }

  private final Function<ClientResponse, Mono<PipelineResponseEntity>> responseToPipelineResponse =
      response -> {
        if (response.statusCode().equals(HttpStatus.OK)) {
          return response.bodyToMono(ConceptGraphStatisticsEntity.class);
        } else if (response.statusCode().equals(HttpStatus.ACCEPTED)) {
          return response.bodyToMono(PipelineStatusEntity.class);
        } else if (ArrayUtils.contains(
            new int[] {
              HttpStatus.FORBIDDEN.value(),
              HttpStatus.NOT_FOUND.value(),
              HttpStatus.BAD_REQUEST.value()
            },
            response.statusCode().value())) {
          return response.bodyToMono(PipelineFailWithExplicit.class);
        } else {
          return response.bodyToMono(PipelineFailEntity.class);
        }
      };

  @Override
  String getSubclassName() {
    return "Pipeline Manager";
  }
}
