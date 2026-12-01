package care.smith.top.top_document_query.concept_graphs_api.model;

import java.io.File;

/** Explicit optional YAML configuration parts for a multipart pipeline start. */
public record PipelineMultipartConfigurations(
    File vectorstoreServer,
    File data,
    File embedding,
    File clustering,
    File graph) {}
