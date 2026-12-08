package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Typed representation of a persisted pipeline configuration. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record StoredPipelineConfiguration(
    String name, String language, StoredInputBinding input, Map<String, Object> config) {
  public StoredPipelineConfiguration {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(input, "input");
    Objects.requireNonNull(config, "config");
    config = Collections.unmodifiableMap(new LinkedHashMap<>(config));
  }
}
