from __future__ import annotations

import math
from unittest.mock import MagicMock

from app.config import settings
from app.embeddings.store import (
    chunk_text,
    format_vector_literal,
    generate_embedding,
    index_document_text,
    save_document_embedding,
    search_similar_documents,
)


def _cosine_similarity(v1: list[float], v2: list[float]) -> float:
    return sum(a * b for a, b in zip(v1, v2))


def test_generate_embedding_is_deterministic_and_normalized():
    text = "Construction d'un bâtiment scolaire en béton armé Secteur A Classe 1"
    vec1 = generate_embedding(text)
    vec2 = generate_embedding(text)

    assert len(vec1) == settings.embedding_dim
    assert vec1 == vec2
    norm = math.sqrt(sum(v * v for v in vec1))
    assert abs(norm - 1.0) < 1e-4
    assert all(v == 0.0 for v in generate_embedding("   "))


def test_generate_embedding_captures_btp_semantic_similarity():
    building_ao = generate_embedding(
        "Travaux de gros oeuvre, construction d'un bâtiment administratif en béton armé"
    )
    building_query = generate_embedding(
        "Entreprise spécialisée en bâtiment et maçonnerie béton"
    )
    water_ao = generate_embedding(
        "Adduction d'eau potable, canalisation hydraulique et station d'épuration"
    )

    assert _cosine_similarity(building_ao, building_query) > _cosine_similarity(
        building_query, water_ao
    )


def test_chunk_text_splits_with_overlap():
    text = " ".join(f"clause{i}" for i in range(400))
    chunks = chunk_text(text, chunk_size=200, overlap=40)
    assert len(chunks) > 1
    assert all(len(c) <= 200 for c in chunks)


def test_save_and_search_embeddings_against_pgvector_mock():
    mock_conn = MagicMock()
    mock_cursor = MagicMock()
    mock_conn.cursor.return_value.__enter__.return_value = mock_cursor
    mock_cursor.fetchone.return_value = (1,)
    mock_cursor.fetchall.return_value = [
        (
            10,
            2,
            0,
            "cps.pdf",
            "CPS",
            "Travaux de construction bâtiment",
            {"reference_ao": "AO-2026-001"},
            0.9123,
        )
    ]

    embedding = generate_embedding("Travaux de construction bâtiment Secteur A")
    literal = format_vector_literal(embedding)
    assert literal.startswith("[") and literal.endswith("]")

    save_document_embedding(
        document_id=10,
        embedding=embedding,
        appel_offre_id=2,
        nom_fichier="cps.pdf",
        document_type="CPS",
        contenu="Travaux de construction bâtiment",
        conn=mock_conn,
    )

    executed_sql = " ".join(call.args[0] for call in mock_cursor.execute.call_args_list)
    assert "CREATE TABLE IF NOT EXISTS document_embeddings" in executed_sql
    assert "INSERT INTO document_embeddings" in executed_sql

    summary = index_document_text(
        document_id=10,
        text="Travaux de construction bâtiment Secteur A Classe 1",
        appel_offre_id=2,
        nom_fichier="cps.pdf",
        document_type="CPS",
        conn=mock_conn,
    )
    assert summary["stored"] is True
    assert summary["chunks_count"] == 1
    assert summary["dimension"] == settings.embedding_dim

    matches = search_similar_documents("construction bâtiment", top_k=3, conn=mock_conn)
    assert len(matches) == 1
    assert matches[0]["document_id"] == 10
    assert matches[0]["similarity"] == 0.9123
