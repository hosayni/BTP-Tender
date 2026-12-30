"""Module de gestion des embeddings et stockage pgvector."""

from app.embeddings.store import (
    chunk_text,
    ensure_embeddings_table,
    format_vector_literal,
    generate_embedding,
    get_db_connection,
    get_embeddings_stats,
    index_document_text,
    save_document_embedding,
    search_similar_documents,
)

__all__ = [
    "chunk_text",
    "ensure_embeddings_table",
    "format_vector_literal",
    "generate_embedding",
    "get_db_connection",
    "get_embeddings_stats",
    "index_document_text",
    "save_document_embedding",
    "search_similar_documents",
]
