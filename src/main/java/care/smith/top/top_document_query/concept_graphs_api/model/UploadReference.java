package care.smith.top.top_document_query.concept_graphs_api.model;

/** Durable reference returned for a document published from a ZIP upload. */
public record UploadReference(String uploadId, String documentId) {
  public UploadReference {
    if (uploadId == null || uploadId.isBlank() || documentId == null || documentId.isBlank()) {
      throw new IllegalArgumentException("Upload reference requires an upload ID and document ID");
    }
  }
}
