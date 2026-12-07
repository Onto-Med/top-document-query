package care.smith.top.top_document_query.concept_graphs_api.model;

import care.smith.top.top_document_query.adapter.DocumentReference;
import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

public class PhraseDocumentObject {
  private String id;
  private List<Integer[]> offsets;
  private DocumentReference reference;
  private UploadReference uploadReference;

  public PhraseDocumentObject() {}

  @JsonCreator
  public PhraseDocumentObject(
      @JsonProperty("id") String id,
      @JsonProperty("offsets") List<Integer[]> offsets,
      @JsonProperty("reference") DocumentReference reference,
      @JsonProperty("uploadReference") UploadReference uploadReference) {
    this.id = id;
    this.offsets = offsets;
    this.reference = reference;
    this.uploadReference = uploadReference;
    validateProvenance();
  }

  /** Also checked at mapping time for instances assembled using setters. */
  public void validateProvenance() {
    if ((reference == null) == (uploadReference == null)) {
      throw new IllegalArgumentException(
          "Graph document requires exactly one provenance reference");
    }
  }

  public DocumentReference getReference() {
    return reference;
  }

  public void setReference(DocumentReference reference) {
    this.reference = reference;
  }

  public UploadReference getUploadReference() {
    return uploadReference;
  }

  public void setUploadReference(UploadReference uploadReference) {
    this.uploadReference = uploadReference;
  }

  public String getId() {
    return id;
  }

  public void setId(String id) {
    this.id = id;
  }

  public List<Integer[]> getOffsets() {
    return offsets;
  }

  public void setOffsets(List<Integer[]> offsets) {
    this.offsets = offsets;
  }
}
