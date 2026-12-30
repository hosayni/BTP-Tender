from __future__ import annotations

import json
from unittest.mock import MagicMock, patch

from fastapi.testclient import TestClient
from PIL import Image

from app.main import app
from app.messaging.consumer import (
    handle_document_uploaded_event,
    setup_rabbitmq_topology,
)
from tests.conftest import build_native_pdf_bytes, build_scanned_pdf_bytes

client = TestClient(app)


def test_analyze_pdf_endpoint_with_native_pdf():
    pdf_bytes = build_native_pdf_bytes(
        [
            "CAHIER DES PRESCRIPTIONS SPECIALES",
            "Reference : AO-2026-777",
            "Qualifications requises : Secteur A - Classe 1",
            "Exigences techniques : Ingenieur genie civil et centrale a beton",
            "Chiffre d'affaires minimum : 8 000 000 DH",
            "Caution provisoire : 120 000 DH",
            "Pieces a fournir : Declaration sur l'honneur, Attestation fiscale, CNSS",
            "Date limite de depot : 25/12/2026 a 10h00",
        ]
    )

    response = client.post(
        "/api/ai/analyze-pdf",
        files={"file": ("cps_test.pdf", pdf_bytes, "application/pdf")},
        data={"document_type": "CPS", "est_scanne": "false"},
    )

    assert response.status_code == 200
    body = response.json()
    assert body["status"] == "COMPLETED"
    assert body["nom_fichier"] == "cps_test.pdf"
    assert body["type_document"] == "CPS"
    assert body["ocr_applique"] is False
    assert body["est_scanne"] is False
    assert body["reference"] == "AO-2026-777"
    assert any("Secteur A" in q for q in body["qualifications_requises"])
    assert any("beton" in t.lower() for t in body["exigences_techniques"])
    assert body["capacite_financiere_min"] == 8_000_000.0
    assert body["caution_provisoire"] == 120_000.0
    assert body["date_limite_depot"] == "2026-12-25T10:00:00"
    assert body["embedding"]["dimension"] == 384


def test_analyze_pdf_endpoint_with_simulated_scanned_pdf_triggers_ocr():
    scanned_bytes = build_scanned_pdf_bytes()
    fake_img = Image.new("RGB", (300, 150), color="white")
    simulated_ocr_text = (
        "AVIS D'APPEL D'OFFRES N° AO-2026-888\n"
        "Qualifications requises : Secteur C - Classe 2\n"
        "Exigences techniques : Conducteur de travaux VRD\n"
        "Capacité financière minimale : 6 000 000 MAD\n"
        "Caution provisoire : 95 000 DH\n"
        "Pièces exigées : Déclaration sur l'honneur, Attestation CNSS, Registre de commerce\n"
        "Date limite de dépôt : 10/01/2027 à 09h30\n"
    )

    with patch(
        "app.ocr.processor.convert_from_bytes", return_value=[fake_img]
    ), patch(
        "app.ocr.processor.pytesseract.image_to_string",
        return_value=simulated_ocr_text,
    ):
        response = client.post(
            "/api/ai/analyze-pdf",
            files={"file": ("avis_scanne.pdf", scanned_bytes, "application/pdf")},
            data={"document_type": "AVIS", "est_scanne": "false"},
        )

    assert response.status_code == 200
    body = response.json()
    assert body["ocr_applique"] is True
    assert body["est_scanne"] is True
    assert body["langues_ocr"] == "fra+ara"
    assert body["reference"] == "AO-2026-888"
    assert any("Secteur C" in q for q in body["qualifications_requises"])
    assert body["capacite_financiere_min"] == 6_000_000.0
    assert body["caution_provisoire"] == 95_000.0
    assert body["date_limite_depot"] == "2027-01-10T09:30:00"


def test_analyze_pdf_endpoint_rejects_invalid_file():
    response = client.post(
        "/api/ai/analyze-pdf",
        files={"file": ("notes.txt", b"ceci n'est pas un pdf", "text/plain")},
    )
    assert response.status_code == 400


def test_analyze_text_and_search_similar_endpoints():
    text_resp = client.post(
        "/api/ai/analyze-text",
        json={
            "text": "Secteur A - Classe 1. Caution provisoire : 50 000 DH. Date limite : 12/02/2027",
            "save_embedding": False,
        },
    )
    assert text_resp.status_code == 200
    assert text_resp.json()["caution_provisoire"] == 50_000.0

    mock_matches = [
        {
            "document_id": 5,
            "appel_offre_id": 1,
            "chunk_index": 0,
            "nom_fichier": "cps.pdf",
            "document_type": "CPS",
            "contenu": "Construction bâtiment",
            "metadata": {},
            "similarity": 0.88,
        }
    ]
    with patch("app.main.search_similar_documents", return_value=mock_matches):
        search_resp = client.post(
            "/api/ai/search-similar",
            json={"query": "construction bâtiment", "top_k": 5},
        )
    assert search_resp.status_code == 200
    assert search_resp.json()["count"] == 1
    assert search_resp.json()["results"][0]["document_id"] == 5

    with patch(
        "app.main.get_embeddings_stats",
        return_value={"documents_count": 3, "chunks_count": 7, "dimension": 384},
    ):
        stats_resp = client.get("/api/ai/stats")
    assert stats_resp.status_code == 200
    assert stats_resp.json()["available"] is True
    assert stats_resp.json()["documents_count"] == 3
    assert stats_resp.json()["chunks_count"] == 7


def test_rabbitmq_topology_and_event_pipeline_publishes_completed_json(tmp_path, monkeypatch):
    pdf_bytes = build_native_pdf_bytes(
        [
            "REGLEMENT DE CONSULTATION",
            "Qualifications requises : Secteur B - Classe 2",
            "Caution provisoire : 75 000 DH",
            "Date limite de depot : 28/12/2026 a 10h00",
        ]
    )
    doc_file = tmp_path / "rc_event.pdf"
    doc_file.write_bytes(pdf_bytes)
    monkeypatch.setattr("app.messaging.consumer.settings", MagicMock(
        ao_exchange="btp.ao.exchange",
        ao_document_queue="ao.document.uploaded.queue",
        ao_document_routing_key="ao.document.uploaded",
        ao_analysis_completed_queue="ao.analysis.completed",
        ao_analysis_completed_routing_key="ao.analysis.completed",
        documents_base_dir=str(tmp_path),
    ))

    mock_channel = MagicMock()
    setup_rabbitmq_topology(mock_channel)
    mock_channel.exchange_declare.assert_called_once()
    assert mock_channel.queue_declare.call_count == 2
    assert mock_channel.queue_bind.call_count == 2

    event_payload = {
        "appelOffreId": 42,
        "reference": "AO-2026-RMQ",
        "documentId": 99,
        "nomFichier": "rc_event.pdf",
        "type": "RC",
        "estScanne": False,
        "uploadedAt": "2026-12-09T12:00:00",
    }

    with patch(
        "app.pipeline.index_document_text",
        return_value={"dimension": 384, "stored": True, "chunks_count": 1, "warning": None},
    ):
        result = handle_document_uploaded_event(event_payload, channel=mock_channel)

    assert result["status"] == "COMPLETED"
    assert result["appel_offre_id"] == 42
    assert result["document_id"] == 99
    assert result["caution_provisoire"] == 75_000.0
    assert result["embedding"]["stored"] is True

    mock_channel.basic_publish.assert_called_once()
    pub_kwargs = mock_channel.basic_publish.call_args.kwargs
    assert pub_kwargs["exchange"] == "btp.ao.exchange"
    assert pub_kwargs["routing_key"] == "ao.analysis.completed"
    published_json = json.loads(pub_kwargs["body"].decode("utf-8"))
    assert published_json["reference"] == "AO-2026-RMQ"
    assert published_json["date_limite_depot"] == "2026-12-28T10:00:00"


def test_rabbitmq_handles_missing_file_and_blocks_path_traversal(tmp_path, monkeypatch):
    monkeypatch.setattr("app.messaging.consumer.settings", MagicMock(
        ao_exchange="btp.ao.exchange",
        ao_document_queue="ao.document.uploaded.queue",
        ao_document_routing_key="ao.document.uploaded",
        ao_analysis_completed_queue="ao.analysis.completed",
        ao_analysis_completed_routing_key="ao.analysis.completed",
        documents_base_dir=str(tmp_path),
    ))
    mock_channel = MagicMock()

    result = handle_document_uploaded_event(
        {
            "appelOffreId": 1,
            "reference": "AO-NO-FILE",
            "documentId": 2,
            "nomFichier": "../../secret.pdf",
            "type": "CPS",
            "estScanne": False,
        },
        channel=mock_channel,
    )

    assert result["status"] == "SKIPPED_NO_FILE"
    mock_channel.basic_publish.assert_called_once()
