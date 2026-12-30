from __future__ import annotations

import base64
import json
from types import SimpleNamespace
from unittest.mock import MagicMock, patch

import pytest
from PIL import Image

from app.messaging.consumer import handle_document_uploaded_event, setup_rabbitmq_topology
from tests.conftest import build_native_pdf_bytes, build_scanned_pdf_bytes


def test_topology_binds_spring_analysis_queue():
    settings = SimpleNamespace(
        ao_exchange="btp.ao.exchange", ao_document_queue="ao.document.uploaded.queue",
        ao_document_routing_key="ao.document.uploaded", ao_analysis_completed_queue="ao.analysis.completed",
        ao_analysis_completed_routing_key="ao.analysis.completed",
    )
    channel = MagicMock()
    with patch("app.messaging.consumer.settings", settings):
        setup_rabbitmq_topology(channel)
    channel.queue_bind.assert_any_call(
        queue="ao.analysis.completed.queue", exchange="btp.ao.exchange", routing_key="ao.analysis.completed"
    )


@pytest.mark.parametrize("scanned", [False, True], ids=["native", "scanned"])
def test_published_analysis_matches_backend_contract(scanned):
    lines = [
        "Qualifications requises : Secteur A - Classe 1",
        "Exigences techniques : Ingenieur genie civil",
        "Pieces a fournir : Declaration sur l'honneur, CNSS",
        "Date limite de depot : 25/12/2026 a 10h00",
    ]
    pdf = build_scanned_pdf_bytes() if scanned else build_native_pdf_bytes(lines)
    channel = MagicMock()
    with patch("app.ocr.processor.convert_from_bytes", return_value=[Image.new("RGB", (300, 150))]), patch(
        "app.ocr.processor.pytesseract.image_to_string", return_value="\n".join(lines)
    ), patch("app.pipeline.index_document_text", return_value={"stored": True}):
        handle_document_uploaded_event(
            {"appelOffreId": 42, "documentId": 99, "nomFichier": "rc.pdf",
             "type": "RC", "contentBase64": base64.b64encode(pdf).decode("ascii")},
            channel=channel,
        )

    channel.basic_publish.assert_called_once()
    message = channel.basic_publish.call_args.kwargs
    assert message["routing_key"] == "ao.analysis.completed"
    assert message["properties"].content_type == "application/json"
    payload = json.loads(message["body"].decode("utf-8"))
    assert payload["status"] == "COMPLETED"
    assert type(payload["appel_offre_id"]) is int and payload["appel_offre_id"] == 42
    assert type(payload["document_id"]) is int and payload["document_id"] == 99
    assert isinstance(payload["texte_extrait"], str) and payload["texte_extrait"]
    assert type(payload["est_scanne"]) is bool and payload["est_scanne"] is scanned
    for field in ("exigences_techniques", "qualifications_requises", "pieces_administratives"):
        assert isinstance(payload[field], list) and all(isinstance(item, str) for item in payload[field])
    assert payload["date_limite_depot"] is None or isinstance(payload["date_limite_depot"], str)
