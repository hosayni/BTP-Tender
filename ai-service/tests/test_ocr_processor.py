from __future__ import annotations

from unittest.mock import MagicMock, patch

import pytest
from PIL import Image
from pytesseract import TesseractError

from app.ocr.processor import (
    extract_text_from_pdf,
    process_pdf_bytes,
    process_pdf_file,
)
from tests.conftest import build_native_pdf_bytes, build_scanned_pdf_bytes


def test_native_pdf_extracts_text_without_ocr(tmp_path):
    pdf_bytes = build_native_pdf_bytes(
        [
            "CAHIER DES PRESCRIPTIONS SPECIALES (CPS)",
            "Appel d'offres ouvert N° AO-2026-101",
            "Objet : Construction d'un lycee technique a Casablanca",
            "Date limite de depot : 30/12/2026 a 10h00",
        ]
    )
    pdf_path = tmp_path / "cps_natif.pdf"
    pdf_path.write_bytes(pdf_bytes)

    with patch("app.ocr.processor.convert_from_bytes") as mock_convert, patch(
        "app.ocr.processor.pytesseract.image_to_string"
    ) as mock_ocr:
        result = process_pdf_file(str(pdf_path), is_scanned=False)

    assert result.used_ocr is False
    assert result.is_scanned is False
    assert result.page_count == 1
    assert "AO-2026-101" in result.text
    assert "30/12/2026" in result.text
    mock_convert.assert_not_called()
    mock_ocr.assert_not_called()


def test_empty_pdf_automatically_triggers_ocr_french_and_arabic(tmp_path):
    scanned_bytes = build_scanned_pdf_bytes()
    pdf_path = tmp_path / "rc_scanne.pdf"
    pdf_path.write_bytes(scanned_bytes)

    fake_img = Image.new("RGB", (200, 100), color="white")
    ocr_text = (
        "REGLEMENT DE CONSULTATION\n"
        "Secteur A - Classe 1\n"
        "الضمان المؤقت : 120 000 DH\n"
        "آخر أجل لإيداع الملفات : 20/01/2027"
    )

    with patch(
        "app.ocr.processor.convert_from_bytes", return_value=[fake_img]
    ) as mock_convert, patch(
        "app.ocr.processor.pytesseract.image_to_string", return_value=ocr_text
    ) as mock_ocr:
        result = process_pdf_file(str(pdf_path), is_scanned=False)

    assert result.used_ocr is True
    assert result.is_scanned is True
    assert result.extraction_method == "ocr_auto"
    assert result.languages == "fra+ara"
    assert "Secteur A - Classe 1" in result.text
    assert "الضمان المؤقت" in result.text
    mock_convert.assert_called_once()
    mock_ocr.assert_called_once()
    assert mock_ocr.call_args.args[0].mode == "L"
    assert mock_ocr.call_args.kwargs["lang"] == "fra+ara"


def test_is_scanned_flag_forces_ocr(tmp_path):
    pdf_bytes = build_native_pdf_bytes(
        ["Texte couche cachee mais document marque estScanne = true"]
    )
    pdf_path = tmp_path / "force_ocr.pdf"
    pdf_path.write_bytes(pdf_bytes)
    fake_img = Image.new("RGB", (100, 100), color="white")

    with patch(
        "app.ocr.processor.convert_from_bytes", return_value=[fake_img]
    ), patch(
        "app.ocr.processor.pytesseract.image_to_string",
        return_value="Texte extrait par OCR force",
    ) as mock_ocr:
        text = extract_text_from_pdf(str(pdf_path), is_scanned=True)

    assert text == "Texte extrait par OCR force"
    mock_ocr.assert_called_once()


def test_ocr_falls_back_to_fra_when_ara_pack_missing():
    scanned_bytes = build_scanned_pdf_bytes()
    fake_img = Image.new("RGB", (100, 100), color="white")

    def _side_effect(_img, lang="fra+ara"):
        if lang == "fra+ara":
            raise TesseractError(1, "Error opening data file /usr/share/tesseract/ara.traineddata")
        return "Texte extrait en francais uniquement"

    with patch(
        "app.ocr.processor.convert_from_bytes", return_value=[fake_img]
    ), patch(
        "app.ocr.processor.pytesseract.image_to_string", side_effect=_side_effect
    ):
        result = process_pdf_bytes(scanned_bytes, is_scanned=True)

    assert result.used_ocr is True
    assert result.languages == "fra"
    assert "Texte extrait en francais uniquement" in result.text


def test_invalid_inputs_raise_clear_errors(tmp_path):
    with pytest.raises(FileNotFoundError):
        process_pdf_file(str(tmp_path / "absent.pdf"))

    with pytest.raises(ValueError):
        process_pdf_bytes(b"")

    with pytest.raises(ValueError):
        process_pdf_bytes(b"Not a PDF content")


def test_mixed_multipage_pdf_runs_selective_ocr_on_empty_pages():
    fake_img = Image.new("RGB", (200, 100), color="white")

    with patch(
        "app.ocr.processor.extract_native_text_from_bytes",
        return_value=(
            "Page 1 native cover text",
            ["Page 1 native cover text", ""],
            2,
            "pdfplumber",
        ),
    ), patch(
        "app.ocr.processor.convert_from_bytes", return_value=[fake_img]
    ) as mock_convert, patch(
        "app.ocr.processor.pytesseract.image_to_string",
        return_value="Page 2 scanned requirements",
    ):
        result = process_pdf_bytes(b"%PDF-1.4 dummy", is_scanned=False)

    assert result.used_ocr is True
    assert result.extraction_method == "pdfplumber+ocr_partial"
    assert "Page 1 native cover text" in result.text
    assert "Page 2 scanned requirements" in result.text
    assert result.pages == ["Page 1 native cover text", "Page 2 scanned requirements"]
    mock_convert.assert_called_once()
    assert mock_convert.call_args.kwargs["first_page"] == 2
    assert mock_convert.call_args.kwargs["last_page"] == 2
