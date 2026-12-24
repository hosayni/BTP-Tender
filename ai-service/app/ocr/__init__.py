"""Module OCR et extraction de texte PDF."""

from app.ocr.processor import (
    PdfExtractionResult,
    extract_native_text_from_bytes,
    extract_ocr_text_from_bytes,
    extract_text_from_pdf,
    process_pdf_bytes,
    process_pdf_file,
)

__all__ = [
    "PdfExtractionResult",
    "extract_native_text_from_bytes",
    "extract_ocr_text_from_bytes",
    "extract_text_from_pdf",
    "process_pdf_bytes",
    "process_pdf_file",
]
