package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonAnySetter;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;

/** Immutable durable identity of a previously accepted ZIP upload. */
public record StoredZipInputBinding(String kind, String uploadId) implements StoredInputBinding {
  @JsonCreator
  public StoredZipInputBinding(
      @JsonProperty("kind") String kind, @JsonProperty("uploadId") String uploadId) {
    if (!"zip".equals(kind)) {
      throw new IllegalArgumentException("Stored ZIP input kind must be 'zip'");
    }
    if (uploadId == null || uploadId.isBlank()) {
      throw new IllegalArgumentException("input.uploadId must be a nonblank string");
    }
    this.kind = kind;
    this.uploadId = uploadId;
  }

  @JsonAnySetter
  public void rejectUnknownProperty(String name, Object value) {
    throw new IllegalArgumentException("Unknown stored ZIP input property: " + name);
  }
}
