package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Immutable selector for a new ZIP upload. */
public record FreshZipInput(String kind) {
  @JsonCreator
  public FreshZipInput(@JsonProperty("kind") String kind) {
    if (!"zip".equals(kind)) {
      throw new IllegalArgumentException("Fresh ZIP input kind must be 'zip'");
    }
    this.kind = kind;
  }

  public FreshZipInput() {
    this("zip");
  }
}
