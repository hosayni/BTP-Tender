from __future__ import annotations

import logging
from contextlib import asynccontextmanager
from typing import Any

from fastapi import FastAPI, File, Form, HTTPException, UploadFile
from fastapi.middleware.cors import CORSMiddleware
from pydantic import BaseModel, Field

from app.config import settings
from app.embeddings.store import get_embeddings_stats, search_similar_documents
from app.messaging.consumer import (
    publish_analysis_completed,
    start_consumer_in_background,
)
from app.pipeline import analyze_pdf_bytes, analyze_raw_text

logger = logging.getLogger(__name__)


@asynccontextmanager
async def lifespan(_app: FastAPI):
    stop_event = None
    thread = None
    if settings.rabbitmq_consumer_enabled:
        stop_event, thread = start_consumer_in_background()
    try:
        yield
    finally:
        if stop_event is not None:
            stop_event.set()
        if thread is not None and thread.is_alive():
            thread.join(timeout=2.0)


app = FastAPI(
    title="BTP-Tender AI Service",
    description="Service d'OCR, extraction d'informations et embeddings pgvector pour les appels d'offres BTP",
    version="0.2.0",
    lifespan=lifespan,
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["http://localhost:5173", "http://127.0.0.1:5173"],
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)


class AnalyzeTextRequest(BaseModel):
    text: str = Field(..., min_length=1)
    document_type: str | None = None
    document_id: int | None = None
    appel_offre_id: int | None = None
    reference: str | None = None
    save_embedding: bool = True


class SearchSimilarRequest(BaseModel):
    query: str = Field(..., min_length=1)
    top_k: int = Field(default=5, ge=1, le=50)
    appel_offre_id: int | None = None


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": "btp-tender-ai-service"}


@app.post("/api/ai/analyze-pdf")
async def analyze_pdf_endpoint(
    file: UploadFile = File(...),
    document_type: str | None = Form(default=None),
    est_scanne: bool = Form(default=False),
    document_id: int | None = Form(default=None),
    appel_offre_id: int | None = Form(default=None),
    reference: str | None = Form(default=None),
    save_embedding: bool = Form(default=True),
    publish_event: bool = Form(default=False),
) -> dict[str, Any]:
    """Analyse un document PDF uploadé (Avis, RC, CPS) : lecture/OCR, extraction JSON et vectorisation."""
    filename = file.filename or "document.pdf"
    pdf_bytes = await file.read()

    if not pdf_bytes:
        raise HTTPException(status_code=400, detail="Le fichier PDF fourni est vide.")

    is_pdf_header = pdf_bytes.lstrip().startswith(b"%PDF")
    if not is_pdf_header:
        raise HTTPException(
            status_code=400,
            detail="Format invalide : veuillez fournir un fichier PDF valide (%PDF).",
        )

    try:
        result = analyze_pdf_bytes(
            pdf_bytes=pdf_bytes,
            filename=filename,
            document_type=document_type,
            is_scanned=est_scanne,
            document_id=document_id,
            appel_offre_id=appel_offre_id,
            reference=reference,
            store_embedding=save_embedding,
        )
    except ValueError as exc:
        raise HTTPException(status_code=400, detail=str(exc)) from exc
    except RuntimeError as exc:
        raise HTTPException(status_code=503, detail=str(exc)) from exc

    if publish_event:
        try:
            publish_analysis_completed(result)
            result["rabbitmq_published"] = True
        except Exception as exc:
            logger.warning("Publication RabbitMQ échouée : %s", exc)
            result["rabbitmq_published"] = False
            result["rabbitmq_warning"] = f"RabbitMQ indisponible : {exc}"

    return result


@app.post("/api/ai/analyze-text")
def analyze_text_endpoint(payload: AnalyzeTextRequest) -> dict[str, Any]:
    """Extrait les exigences structurées et génère les embeddings à partir d'un texte brut."""
    if not payload.text.strip():
        raise HTTPException(status_code=400, detail="Le texte fourni est vide.")

    return analyze_raw_text(
        text=payload.text,
        document_type=payload.document_type,
        document_id=payload.document_id,
        appel_offre_id=payload.appel_offre_id,
        reference=payload.reference,
        store_embedding=payload.save_embedding,
    )


@app.post("/api/ai/search-similar")
def search_similar_endpoint(payload: SearchSimilarRequest) -> dict[str, Any]:
    """Recherche sémantique des documents d'appels d'offres dans pgvector."""
    try:
        matches = search_similar_documents(
            query_text=payload.query,
            top_k=payload.top_k,
            appel_offre_id=payload.appel_offre_id,
        )
    except Exception as exc:
        raise HTTPException(
            status_code=503,
            detail=f"Recherche vectorielle pgvector indisponible : {exc}",
        ) from exc

    return {
        "query": payload.query,
        "count": len(matches),
        "results": matches,
    }


@app.get("/api/ai/stats")
def embeddings_stats_endpoint() -> dict[str, Any]:
    """Retourne les statistiques d'indexation vectorielle pgvector."""
    try:
        return {"available": True, **get_embeddings_stats()}
    except Exception as exc:
        return {
            "available": False,
            "documents_count": 0,
            "chunks_count": 0,
            "dimension": settings.embedding_dim,
            "warning": f"PostgreSQL/pgvector indisponible : {exc}",
        }
