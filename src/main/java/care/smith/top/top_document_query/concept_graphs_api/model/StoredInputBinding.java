package care.smith.top.top_document_query.concept_graphs_api.model;

import com.fasterxml.jackson.annotation.JsonSubTypes;
import com.fasterxml.jackson.annotation.JsonTypeInfo;

/** Durable input selector returned with a stored pipeline configuration. */
@JsonTypeInfo(
    use = JsonTypeInfo.Id.NAME,
    include = JsonTypeInfo.As.EXISTING_PROPERTY,
    property = "kind",
    visible = true)
@JsonSubTypes({
  @JsonSubTypes.Type(value = ServerInputBinding.class, name = "server"),
  @JsonSubTypes.Type(value = StoredZipInputBinding.class, name = "zip")
})
public sealed interface StoredInputBinding permits ServerInputBinding, StoredZipInputBinding {
  String kind();
}
