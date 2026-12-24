from __future__ import annotations

import logging
from datetime import datetime, timezone
from typing import Any

from app.config import settings
from app.embeddings.store import generate_embedding, index_document_text
from app.extraction.extractor import extract_tender_requirements
from app.ocr.processor import PdfExtractionResult, process_pdf_bytes

logger = logging.getLogger(__name__)


def _persist_or_preview_embedding(
    text: str,
    document_id: int | None,
    appel_offre_id: int | None,
    filename: str | None,
    document_type: str | None,
    extracted: dict[str, Any],
    store_embedding: bool,
) -> dict[str, Any]:
    if not (text or "").strip():
        return {
            "dimension": settings.embedding_dim,
            "stored": False,
            "chunks_count": 0,
            "warning": "Texte extrait vide : aucun vecteur généré.",
        }

    if not store_embedding:
        _ = generate_embedding(text)
        return {
            "dimension": settings.embedding_dim,
            "stored": False,
            "chunks_count": 1,
            "warning": "Persistance pgvector désactivée pour cette requête.",
        }

    if document_id is None:
        _ = generate_embedding(text)
        return {
            "dimension": settings.embedding_dim,
            "stored": False,
            "chunks_count": 1,
            "warning": "document_id non fourni : vecteur généré en mémoire (fournissez un document_id pour l'enregistrer dans pgvector).",
        }

    metadata = {
        "reference_ao": extracted.get("reference_ao"),
        "date_limite_depot": extracted.get("date_limite_depot"),
        "qualifications_requises": extracted.get("qualifications_requises", []),
        "capacite_financiere_min": extracted.get("capacite_financiere_min"),
    }

    try:
        return index_document_text(
            document_id=document_id,
            text=text,
            appel_offre_id=appel_offre_id,
            nom_fichier=filename,
            document_type=document_type or extracted.get("document_type"),
            metadata=metadata,
        )
    except Exception as exc:
        logger.warning(
            "Impossible de stocker l'embedding pgvector (document_id=%s) : %s",
            document_id,
            exc,
        )
        return {
            "dimension": settings.embedding_dim,
            "stored": False,
            "chunks_count": 0,
            "warning": f"Stockage pgvector indisponible : {exc}",
        }


def _assemble_analysis_payload(
    text: str,
    filename: str | None,
    document_type: str | None,
    document_id: int | None,
    appel_offre_id: int | None,
    reference: str | None,
    ocr_result: PdfExtractionResult | None,
    store_embedding: bool,
) -> dict[str, Any]:
    extracted = extract_tender_requirements(text, document_type=document_type)
    resolved_type = document_type or extracted.get("document_type")
    embedding_info = _persist_or_preview_embedding(
        text=text,
        document_id=document_id,
        appel_offre_id=appel_offre_id,
        filename=filename,
        document_type=resolved_type,
        extracted=extracted,
        store_embedding=store_embedding,
    )

    return {
        "status": "COMPLETED",
        "appel_offre_id": appel_offre_id,
        "reference": reference or extracted.get("reference_ao"),
        "document_id": document_id,
        "nom_fichier": filename,
        "type_document": resolved_type,
        "est_scanne": ocr_result.is_scanned if ocr_result else False,
        "ocr_applique": ocr_result.used_ocr if ocr_result else False,
        "methode_extraction": ocr_result.extraction_method if ocr_result else "raw_text",
        "langues_ocr": ocr_result.languages if ocr_result else None,
        "nombre_pages": ocr_result.page_count if ocr_result else 1,
        "texte_extrait": text,
        "exigences_techniques": extracted["exigences_techniques"],
        "qualifications_requises": extracted["qualifications_requises"],
        "capacite_financiere": extracted["capacite_financiere"],
        "capacite_financiere_min": extracted["capacite_financiere_min"],
        "caution_provisoire": extracted["caution_provisoire"],
        "estimation_cout": extracted["estimation_cout"],
        "pieces_administratives": extracted["pieces_administratives"],
        "clauses_eliminatoires": extracted["clauses_eliminatoires"],
        "delai_execution": extracted["delai_execution"],
        "date_limite_depot": extracted["date_limite_depot"],
        "date_limite_brute": extracted["date_limite_brute"],
        "matching_payload": extracted["matching_payload"],
        "extraction": extracted,
        "embedding": embedding_info,
        "analyzed_at": datetime.now(timezone.utc).isoformat(),
    }


def analyze_pdf_bytes(
    pdf_bytes: bytes,
    filename: str = "document.pdf",
    document_type: str | None = None,
    is_scanned: bool = False,
    document_id: int | None = None,
    appel_offre_id: int | None = None,
    reference: str | None = None,
    store_embedding: bool = True,
) -> dict[str, Any]:
    """Exécute le pipeline complet PDF/OCR -> Extraction IA -> Embeddings pgvector."""
    ocr_result = process_pdf_bytes(
        pdf_bytes,
        is_scanned=is_scanned,
        document_type=document_type,
    )
    return _assemble_analysis_payload(
        text=ocr_result.text,
        filename=filename,
        document_type=document_type,
        document_id=document_id,
        appel_offre_id=appel_offre_id,
        reference=reference,
        ocr_result=ocr_result,
        store_embedding=store_embedding,
    )


def analyze_raw_text(
    text: str,
    filename: str | None = None,
    document_type: str | None = None,
    document_id: int | None = None,
    appel_offre_id: int | None = None,
    reference: str | None = None,
    store_embedding: bool = True,
) -> dict[str, Any]:
    """Exécute l'extraction IA et la vectorisation à partir d'un texte déjà extrait."""
    return _assemble_analysis_payload(
        text=text,
        filename=filename,
        document_type=document_type,
        document_id=document_id,
        appel_offre_id=appel_offre_id,
        reference=reference,
        ocr_result=None,
        store_embedding=store_embedding,
    )
