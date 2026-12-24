from __future__ import annotations

import hashlib
import json
import math
import re
import unicodedata
from typing import Any

import psycopg2

from app.config import settings

_TOKEN_RE = re.compile(r"[a-z0-9\u0600-\u06ff]{2,}", re.IGNORECASE)

_BTP_CONCEPT_GROUPS: dict[str, tuple[str, ...]] = {
    "concept_batiment": (
        "batiment", "construction", "edifice", "gros", "oeuvre", "maconnerie",
        "beton", "charpente", "etancheite", "menuiserie", "peinture", "lycee", "hopital",
        "بناء", "بناية", "أشغال",
    ),
    "concept_route": (
        "route", "voirie", "vrd", "chaussee", "asphalte", "enrobe", "bitume",
        "terrassement", "ouvrage", "pont", "trottoir", "طريق", "تهيئة",
    ),
    "concept_hydraulique": (
        "hydraulique", "assainissement", "eau", "potable", "canalisation",
        "reseau", "conduite", "station", "epuration", "barrage", "forage", "ماء", "تطهير",
    ),
    "concept_energie": (
        "electricite", "electrique", "eclairage", "energie", "solaire",
        "transformateur", "poste", "cable", "photovoltaique", "كهرباء",
    ),
    "concept_finance": (
        "capacite", "financiere", "chiffre", "affaires", "caution", "provisoire",
        "estimation", "montant", "bilan", "garantie", "dirhams", "mad", "ضمان",
    ),
    "concept_qualification": (
        "qualification", "classification", "secteur", "classe", "certificat",
        "agrement", "iso", "experience", "reference", "تأهيل", "تصنيف",
    ),
    "concept_administratif": (
        "declaration", "honneur", "fiscale", "cnss", "registre", "commerce",
        "attestation", "engagement", "bordereau", "cps", "rc", "avis", "وثائق",
    ),
}

_TERM_TO_CONCEPT: dict[str, str] = {
    term: concept
    for concept, terms in _BTP_CONCEPT_GROUPS.items()
    for term in terms
}


def _normalize_text(text: str) -> str:
    normalized = unicodedata.normalize("NFKD", text or "")
    stripped = "".join(ch for ch in normalized if not unicodedata.combining(ch))
    return stripped.lower()


def _signed_feature_hash(feature: str, dim: int) -> tuple[int, float]:
    digest = hashlib.blake2b(feature.encode("utf-8"), digest_size=8).digest()
    raw_int = int.from_bytes(digest, byteorder="big", signed=False)
    index = raw_int % dim
    sign = 1.0 if ((raw_int >> 63) & 1) == 0 else -1.0
    return index, sign


def generate_embedding(text: str, dim: int | None = None) -> list[float]:
    """Génère un vecteur d'embedding L2-normalisé (384 dims) adapté au domaine BTP FR/AR."""
    target_dim = settings.embedding_dim if dim is None else dim
    if target_dim <= 0:
        raise ValueError("La dimension de l'embedding doit être strictement positive.")

    vector = [0.0] * target_dim
    normalized = _normalize_text(text)
    tokens = _TOKEN_RE.findall(normalized)
    if not tokens:
        return vector

    for token in tokens:
        idx, sign = _signed_feature_hash(f"w:{token}", target_dim)
        vector[idx] += sign * 1.5

        concept = _TERM_TO_CONCEPT.get(token)
        if concept is not None:
            c_idx, c_sign = _signed_feature_hash(f"c:{concept}", target_dim)
            vector[c_idx] += c_sign * 2.5

        if len(token) >= 4:
            for pos in range(len(token) - 2):
                ngram = token[pos : pos + 3]
                g_idx, g_sign = _signed_feature_hash(f"g:{ngram}", target_dim)
                vector[g_idx] += g_sign * 0.4

    norm = math.sqrt(sum(v * v for v in vector))
    if norm == 0.0:
        return vector

    return [round(v / norm, 6) for v in vector]


def chunk_text(
    text: str,
    chunk_size: int | None = None,
    overlap: int | None = None,
) -> list[str]:
    """Découpe un texte long en segments avec recouvrement pour l'indexation vectorielle."""
    cleaned = " ".join((text or "").split())
    if not cleaned:
        return []

    size = settings.embedding_chunk_size if chunk_size is None else chunk_size
    step_overlap = settings.embedding_chunk_overlap if overlap is None else overlap
    if size <= 0:
        return [cleaned]
    step = max(1, size - max(0, step_overlap))

    chunks: list[str] = []
    start = 0
    while start < len(cleaned):
        end = min(len(cleaned), start + size)
        chunks.append(cleaned[start:end])
        if end >= len(cleaned):
            break
        start += step
    return chunks


def format_vector_literal(embedding: list[float]) -> str:
    """Convertit un vecteur Python en littéral compatible pgvector '[x1,x2,...]'."""
    return "[" + ",".join(f"{float(v):.6f}" for v in embedding) + "]"


def get_db_connection():
    """Ouvre une connexion PostgreSQL (pgvector)."""
    return psycopg2.connect(
        host=settings.postgres_host,
        port=settings.postgres_port,
        dbname=settings.postgres_db,
        user=settings.postgres_user,
        password=settings.postgres_password,
    )


def ensure_embeddings_table(conn, dim: int | None = None) -> None:
    """Crée l'extension pgvector, la table document_embeddings et ses index si absents."""
    target_dim = settings.embedding_dim if dim is None else dim
    with conn.cursor() as cur:
        cur.execute("SELECT 1 FROM pg_extension WHERE extname = 'vector';")
        if cur.fetchone() is None:
            cur.execute("CREATE EXTENSION IF NOT EXISTS vector;")
        cur.execute(
            f"""
            CREATE TABLE IF NOT EXISTS document_embeddings (
                id BIGSERIAL PRIMARY KEY,
                document_id BIGINT NOT NULL,
                appel_offre_id BIGINT,
                chunk_index INTEGER NOT NULL DEFAULT 0,
                nom_fichier TEXT,
                document_type TEXT,
                contenu TEXT,
                metadata JSONB NOT NULL DEFAULT '{{}}'::jsonb,
                embedding vector({int(target_dim)}) NOT NULL,
                created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
                UNIQUE (document_id, chunk_index)
            );
            """
        )
        cur.execute(
            """
            CREATE INDEX IF NOT EXISTS idx_document_embeddings_ao
            ON document_embeddings (appel_offre_id);
            """
        )
        cur.execute(
            """
            CREATE INDEX IF NOT EXISTS idx_document_embeddings_hnsw
            ON document_embeddings USING hnsw (embedding vector_cosine_ops);
            """
        )


def save_document_embedding(
    document_id: int,
    embedding: list[float],
    appel_offre_id: int | None = None,
    chunk_index: int = 0,
    nom_fichier: str | None = None,
    document_type: str | None = None,
    contenu: str | None = None,
    metadata: dict[str, Any] | None = None,
    conn=None,
    ensure_schema: bool = True,
) -> None:
    """Persiste ou met à jour un vecteur d'embedding dans PostgreSQL/pgvector."""
    if not embedding:
        raise ValueError("Le vecteur d'embedding ne peut pas être vide.")
    if len(embedding) != settings.embedding_dim:
        raise ValueError(
            f"Dimension d'embedding invalide : attendu {settings.embedding_dim}, reçu {len(embedding)}."
        )

    owns_conn = conn is None
    active_conn = conn if conn is not None else get_db_connection()
    vector_literal = format_vector_literal(embedding)
    metadata_json = json.dumps(metadata or {}, ensure_ascii=False)

    try:
        if ensure_schema:
            ensure_embeddings_table(active_conn, dim=len(embedding))
        with active_conn.cursor() as cur:
            cur.execute(
                """
                INSERT INTO document_embeddings (
                    document_id,
                    appel_offre_id,
                    chunk_index,
                    nom_fichier,
                    document_type,
                    contenu,
                    metadata,
                    embedding
                )
                VALUES (%s, %s, %s, %s, %s, %s, %s::jsonb, %s::vector)
                ON CONFLICT (document_id, chunk_index) DO UPDATE SET
                    appel_offre_id = COALESCE(EXCLUDED.appel_offre_id, document_embeddings.appel_offre_id),
                    nom_fichier = COALESCE(EXCLUDED.nom_fichier, document_embeddings.nom_fichier),
                    document_type = COALESCE(EXCLUDED.document_type, document_embeddings.document_type),
                    contenu = EXCLUDED.contenu,
                    metadata = EXCLUDED.metadata,
                    embedding = EXCLUDED.embedding,
                    created_at = NOW();
                """,
                (
                    document_id,
                    appel_offre_id,
                    chunk_index,
                    nom_fichier,
                    document_type,
                    contenu,
                    metadata_json,
                    vector_literal,
                ),
            )
        if owns_conn:
            active_conn.commit()
    except Exception:
        if owns_conn:
            active_conn.rollback()
        raise
    finally:
        if owns_conn:
            active_conn.close()


def index_document_text(
    document_id: int,
    text: str,
    appel_offre_id: int | None = None,
    nom_fichier: str | None = None,
    document_type: str | None = None,
    metadata: dict[str, Any] | None = None,
    conn=None,
) -> dict[str, Any]:
    """Découpe le texte extrait, génère ses embeddings et les stocke dans pgvector."""
    chunks = chunk_text(text)
    if not chunks:
        return {
            "dimension": settings.embedding_dim,
            "stored": False,
            "chunks_count": 0,
            "warning": "Texte vide : aucun vecteur généré.",
        }

    owns_conn = conn is None
    active_conn = conn if conn is not None else get_db_connection()

    try:
        ensure_embeddings_table(active_conn, dim=settings.embedding_dim)
        for idx, chunk in enumerate(chunks):
            vec = generate_embedding(chunk)
            save_document_embedding(
                document_id=document_id,
                embedding=vec,
                appel_offre_id=appel_offre_id,
                chunk_index=idx,
                nom_fichier=nom_fichier,
                document_type=document_type,
                contenu=chunk,
                metadata=metadata,
                conn=active_conn,
                ensure_schema=False,
            )
        if owns_conn:
            active_conn.commit()
        return {
            "dimension": settings.embedding_dim,
            "stored": True,
            "chunks_count": len(chunks),
            "warning": None,
        }
    except Exception:
        if owns_conn:
            active_conn.rollback()
        raise
    finally:
        if owns_conn:
            active_conn.close()


def search_similar_documents(
    query_text: str,
    top_k: int = 5,
    appel_offre_id: int | None = None,
    conn=None,
) -> list[dict[str, Any]]:
    """Recherche les documents/segments les plus proches sémantiquement via distance cosinus pgvector."""
    query_vec = generate_embedding(query_text)
    if not any(query_vec):
        return []

    vector_literal = format_vector_literal(query_vec)
    owns_conn = conn is None
    active_conn = conn if conn is not None else get_db_connection()

    try:
        with active_conn.cursor() as cur:
            if appel_offre_id is not None:
                cur.execute(
                    """
                    SELECT
                        document_id,
                        appel_offre_id,
                        chunk_index,
                        nom_fichier,
                        document_type,
                        contenu,
                        metadata,
                        1 - (embedding <=> %s::vector) AS similarity
                    FROM document_embeddings
                    WHERE appel_offre_id = %s
                    ORDER BY embedding <=> %s::vector ASC
                    LIMIT %s;
                    """,
                    (vector_literal, appel_offre_id, vector_literal, top_k),
                )
            else:
                cur.execute(
                    """
                    SELECT
                        document_id,
                        appel_offre_id,
                        chunk_index,
                        nom_fichier,
                        document_type,
                        contenu,
                        metadata,
                        1 - (embedding <=> %s::vector) AS similarity
                    FROM document_embeddings
                    ORDER BY embedding <=> %s::vector ASC
                    LIMIT %s;
                    """,
                    (vector_literal, vector_literal, top_k),
                )
            rows = cur.fetchall()

        results: list[dict[str, Any]] = []
        for row in rows:
            results.append(
                {
                    "document_id": row[0],
                    "appel_offre_id": row[1],
                    "chunk_index": row[2],
                    "nom_fichier": row[3],
                    "document_type": row[4],
                    "contenu": row[5],
                    "metadata": row[6] or {},
                    "similarity": round(float(row[7]), 6),
                }
            )
        return results
    finally:
        if owns_conn:
            active_conn.close()


def get_embeddings_stats(conn=None) -> dict[str, Any]:
    """Retourne le nombre de documents et de vecteurs indexés dans pgvector."""
    owns_conn = conn is None
    active_conn = conn if conn is not None else get_db_connection()
    try:
        with active_conn.cursor() as cur:
            cur.execute(
                """
                SELECT
                    COUNT(DISTINCT document_id) AS documents_count,
                    COUNT(*) AS chunks_count
                FROM document_embeddings;
                """
            )
            row = cur.fetchone()
        return {
            "documents_count": int(row[0]) if row else 0,
            "chunks_count": int(row[1]) if row else 0,
            "dimension": settings.embedding_dim,
        }
    finally:
        if owns_conn:
            active_conn.close()
