package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

/** Language-specific editing defaults, not a persisted pipeline or evidence of an input binding. */
@JsonIgnoreProperties(ignoreUnknown = true)
public record DefaultPipelineConfiguration(
    String name, String language, Map<String, Object> config) {
  public DefaultPipelineConfiguration {
    Objects.requireNonNull(name, "name");
    Objects.requireNonNull(language, "language");
    Objects.requireNonNull(config, "config");
    config = Collections.unmodifiableMap(new LinkedHashMap<>(config));
  }
}
