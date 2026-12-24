from __future__ import annotations

import io
import logging
from dataclasses import dataclass, field
from pathlib import Path

import pdfplumber
from PIL import ImageOps
from pdf2image import convert_from_bytes
from pypdf import PdfReader
import pytesseract
from pytesseract import TesseractError

from app.config import settings

logger = logging.getLogger(__name__)


@dataclass
class PdfExtractionResult:
    """Résultat structuré de la lecture d'un document PDF (natif ou OCR)."""

    text: str
    page_count: int
    used_ocr: bool
    is_scanned: bool
    extraction_method: str
    languages: str | None = None
    pages: list[str] = field(default_factory=list)


def _has_meaningful_text(text: str, min_alnum_chars: int | None = None) -> bool:
    """Vérifie si le texte extrait contient suffisamment de caractères alphanumériques."""
    threshold = settings.ocr_min_alnum_chars if min_alnum_chars is None else min_alnum_chars
    alnum_count = sum(1 for ch in (text or "") if ch.isalnum())
    return alnum_count >= threshold


def _extract_pages_with_pdfplumber(pdf_bytes: bytes) -> list[str]:
    """Extrait le texte page par page via pdfplumber (efficace sur tableaux RC/CPS)."""
    pages: list[str] = []
    with pdfplumber.open(io.BytesIO(pdf_bytes)) as pdf:
        for page in pdf.pages:
            pages.append((page.extract_text() or "").strip())
    return pages


def _extract_pages_with_pypdf(pdf_bytes: bytes) -> list[str]:
    """Extrait le texte page par page via pypdf."""
    reader = PdfReader(io.BytesIO(pdf_bytes))
    return [(page.extract_text() or "").strip() for page in reader.pages]


def extract_native_text_from_bytes(pdf_bytes: bytes) -> tuple[str, list[str], int, str]:
    """Extrait le texte natif d'un PDF via pdfplumber avec repli/complément pypdf."""
    plumber_pages: list[str] = []
    pypdf_pages: list[str] = []
    method = "pdfplumber"

    try:
        plumber_pages = _extract_pages_with_pdfplumber(pdf_bytes)
    except Exception as exc:
        logger.debug("pdfplumber a échoué, repli sur pypdf : %s", exc)

    try:
        pypdf_pages = _extract_pages_with_pypdf(pdf_bytes)
    except Exception as exc:
        logger.debug("pypdf a échoué : %s", exc)
        if not plumber_pages:
            raise ValueError(f"Impossible de lire le document PDF : {exc}") from exc

    if not plumber_pages and not pypdf_pages:
        return "", [], 0, "empty"

    if plumber_pages and pypdf_pages:
        page_count = max(len(plumber_pages), len(pypdf_pages))
        merged_pages: list[str] = []
        used_pypdf = False
        for idx in range(page_count):
            p_text = plumber_pages[idx] if idx < len(plumber_pages) else ""
            y_text = pypdf_pages[idx] if idx < len(pypdf_pages) else ""
            if _has_meaningful_text(p_text, 1) or not y_text:
                merged_pages.append(p_text)
            else:
                merged_pages.append(y_text)
                used_pypdf = True
        method = "pdfplumber+pypdf" if used_pypdf else "pdfplumber"
        combined = "\n\n".join(p for p in merged_pages if p).strip()
        return combined, merged_pages, page_count, method

    pages = plumber_pages if plumber_pages else pypdf_pages
    method = "pdfplumber" if plumber_pages else "pypdf"
    combined = "\n\n".join(p for p in pages if p).strip()
    return combined, pages, len(pages), method


def _preprocess_image_for_ocr(image):
    """Améliore le contraste d'une page scannée avant passage à Tesseract."""
    try:
        gray = image.convert("L")
        return ImageOps.autocontrast(gray, cutoff=1)
    except Exception:
        return image


def _ocr_single_image(image, lang: str) -> tuple[str, str]:
    """Exécute pytesseract sur une image avec repli de langue si un pack manque."""
    prepared = _preprocess_image_for_ocr(image)
    try:
        text = pytesseract.image_to_string(prepared, lang=lang)
        return text.strip(), lang
    except TesseractError as exc:
        fallback = settings.ocr_fallback_language
        if lang != fallback and ("Failed loading language" in str(exc) or "Error opening data file" in str(exc)):
            logger.warning(
                "Pack OCR '%s' indisponible (%s), repli vers '%s'.",
                lang,
                exc,
                fallback,
            )
            text = pytesseract.image_to_string(prepared, lang=fallback)
            return text.strip(), fallback
        raise


def extract_ocr_text_from_bytes(
    pdf_bytes: bytes,
    lang: str | None = None,
    dpi: int | None = None,
) -> tuple[str, list[str], int, str]:
    """Convertit les pages PDF en images (pdf2image) et applique l'OCR Tesseract (fra+ara)."""
    target_lang = lang or settings.ocr_languages
    target_dpi = dpi or settings.ocr_dpi

    try:
        images = convert_from_bytes(pdf_bytes, dpi=target_dpi)
    except Exception as exc:
        raise RuntimeError(
            f"Échec de conversion PDF -> images via pdf2image (poppler requis) : {exc}"
        ) from exc

    ocr_pages: list[str] = []
    effective_lang = target_lang
    for image in images:
        page_text, effective_lang = _ocr_single_image(image, effective_lang)
        ocr_pages.append(page_text)

    combined = "\n\n".join(p for p in ocr_pages if p).strip()
    return combined, ocr_pages, len(images), effective_lang


def process_pdf_bytes(
    pdf_bytes: bytes,
    is_scanned: bool = False,
    document_type: str | None = None,
    lang: str | None = None,
) -> PdfExtractionResult:
    """Lit un PDF (Avis, RC, CPS) et déclenche l'OCR si scanné ou texte vide."""
    _ = document_type
    if not pdf_bytes:
        raise ValueError("Le fichier PDF fourni est vide.")

    if not pdf_bytes.lstrip().startswith(b"%PDF"):
        raise ValueError("Le fichier fourni n'est pas un document PDF valide.")

    if is_scanned:
        ocr_text, ocr_pages, page_count, used_lang = extract_ocr_text_from_bytes(
            pdf_bytes, lang=lang
        )
        return PdfExtractionResult(
            text=ocr_text,
            page_count=page_count,
            used_ocr=True,
            is_scanned=True,
            extraction_method="ocr",
            languages=used_lang,
            pages=ocr_pages,
        )

    native_text, native_pages, page_count, native_method = extract_native_text_from_bytes(
        pdf_bytes
    )
    if _has_meaningful_text(native_text):
        empty_indices = [
            idx for idx, page_txt in enumerate(native_pages) if not _has_meaningful_text(page_txt, 5)
        ]
        if empty_indices and len(native_pages) > 1:
            target_lang = lang or settings.ocr_languages
            target_dpi = settings.ocr_dpi
            ocr_applied_count = 0
            used_lang: str | None = None
            merged_pages = list(native_pages)
            for idx in empty_indices:
                try:
                    imgs = convert_from_bytes(
                        pdf_bytes,
                        dpi=target_dpi,
                        first_page=idx + 1,
                        last_page=idx + 1,
                    )
                    if imgs:
                        page_ocr, used_lang = _ocr_single_image(imgs[0], used_lang or target_lang)
                        if page_ocr:
                            merged_pages[idx] = page_ocr
                            ocr_applied_count += 1
                except Exception as exc:
                    logger.debug("OCR sélectif ignoré sur la page %d : %s", idx + 1, exc)
                    break

            if ocr_applied_count > 0:
                combined = "\n\n".join(p for p in merged_pages if p).strip()
                return PdfExtractionResult(
                    text=combined,
                    page_count=page_count,
                    used_ocr=True,
                    is_scanned=False,
                    extraction_method=f"{native_method}+ocr_partial",
                    languages=used_lang,
                    pages=merged_pages,
                )

        return PdfExtractionResult(
            text=native_text,
            page_count=page_count,
            used_ocr=False,
            is_scanned=False,
            extraction_method=native_method,
            languages=None,
            pages=native_pages,
        )

    logger.info(
        "Texte natif vide ou insuffisant (%d car.), déclenchement automatique de l'OCR.",
        len(native_text),
    )
    ocr_text, ocr_pages, ocr_page_count, used_lang = extract_ocr_text_from_bytes(
        pdf_bytes, lang=lang
    )
    return PdfExtractionResult(
        text=ocr_text,
        page_count=ocr_page_count or page_count,
        used_ocr=True,
        is_scanned=True,
        extraction_method="ocr_auto",
        languages=used_lang,
        pages=ocr_pages,
    )


def process_pdf_file(
    file_path: str,
    is_scanned: bool = False,
    document_type: str | None = None,
    lang: str | None = None,
) -> PdfExtractionResult:
    """Lit un document PDF depuis le disque et retourne le résultat d'extraction."""
    path = Path(file_path)
    if not path.exists():
        raise FileNotFoundError(f"Document introuvable : {file_path}")
    return process_pdf_bytes(
        path.read_bytes(),
        is_scanned=is_scanned,
        document_type=document_type,
        lang=lang,
    )


def extract_text_from_pdf(file_path: str, is_scanned: bool = False) -> str:
    """Extrait le texte d'un document PDF (natif via pdfplumber/pypdf ou OCR via pdf2image/pytesseract)."""
    return process_pdf_file(file_path, is_scanned=is_scanned).text
