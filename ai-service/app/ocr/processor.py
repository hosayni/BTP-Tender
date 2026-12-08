from pathlib import Path
from pypdf import PdfReader
import pytesseract


def extract_text_from_pdf(file_path: str, is_scanned: bool = False) -> str:
    """Extrait le texte d'un document PDF (natif via pypdf ou OCR via pytesseract)."""
    path = Path(file_path)
    if not path.exists():
        raise FileNotFoundError(f"Document introuvable : {file_path}")

    if not is_scanned:
        reader = PdfReader(str(path))
        pages_text = [page.extract_text() or "" for page in reader.pages]
        return "\n".join(pages_text).strip()

    # Point d'extension OCR (conversion PDF -> images à brancher avec pdf2image/Pillow)
    return pytesseract.image_to_string(str(path), lang="fra").strip()
