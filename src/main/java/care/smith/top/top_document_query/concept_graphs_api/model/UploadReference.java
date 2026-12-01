package care.smith.top.top_document_query.concept_graphs_api.model;

/** Durable reference returned for a document published from a ZIP upload. */
public record UploadReference(String uploadId, String documentId) {}
