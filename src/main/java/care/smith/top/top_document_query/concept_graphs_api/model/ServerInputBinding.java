package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Immutable selector for documents held by a document server. */
public record ServerInputBinding(String kind, String dataSourceId, String index)
    implements StoredInputBinding {

  @JsonCreator
  public ServerInputBinding(
      @JsonProperty("kind") String kind,
      @JsonProperty("dataSourceId") String dataSourceId,
      @JsonProperty("index") String index) {
    if (!"server".equals(kind)) {
      throw new IllegalArgumentException("Server input kind must be 'server'");
    }
    requireNonblank(dataSourceId, "dataSourceId");
    requireNonblank(index, "index");
    this.kind = kind;
    this.dataSourceId = dataSourceId;
    this.index = index;
  }

  public ServerInputBinding(String dataSourceId, String index) {
    this("server", dataSourceId, index);
  }

  @JsonAnySetter
  public void rejectUnknownProperty(String name, Object value) {
    throw new IllegalArgumentException("Unknown server input property: " + name);
  }

  private static void requireNonblank(String value, String field) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException("input." + field + " must be a nonblank string");
    }
  }
}
