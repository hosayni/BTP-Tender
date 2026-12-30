from __future__ import annotations

import base64
import json
import logging
import threading
from datetime import datetime, timezone
from pathlib import Path
from typing import Any, Callable

import pika

from app.config import settings
from app.pipeline import analyze_pdf_bytes, analyze_raw_text

logger = logging.getLogger(__name__)

AO_ANALYSIS_COMPLETED_QUEUE = "ao.analysis.completed.queue"


def _build_connection_parameters() -> pika.ConnectionParameters:
    credentials = pika.PlainCredentials(settings.rabbitmq_user, settings.rabbitmq_pass)
    return pika.ConnectionParameters(
        host=settings.rabbitmq_host,
        port=settings.rabbitmq_port,
        credentials=credentials,
        connection_attempts=1,
        socket_timeout=3.0,
        heartbeat=60,
    )


def setup_rabbitmq_topology(channel) -> None:
    """Déclare l'exchange et les files RabbitMQ (ao.document.uploaded & ao.analysis.completed)."""
    channel.exchange_declare(
        exchange=settings.ao_exchange,
        exchange_type="topic",
        durable=True,
    )
    channel.queue_declare(queue=settings.ao_document_queue, durable=True)
    channel.queue_bind(
        queue=settings.ao_document_queue,
        exchange=settings.ao_exchange,
        routing_key=settings.ao_document_routing_key,
    )
    # L'ancienne valeur par défaut utilisait la clé de routage comme nom de file.
    # Utiliser la file consommée par Spring pour éviter une seconde file sans lecteur.
    analysis_queue = settings.ao_analysis_completed_queue
    if analysis_queue == "ao.analysis.completed":
        analysis_queue = AO_ANALYSIS_COMPLETED_QUEUE
    channel.queue_declare(queue=analysis_queue, durable=True)
    channel.queue_bind(
        queue=analysis_queue,
        exchange=settings.ao_exchange,
        routing_key=settings.ao_analysis_completed_routing_key,
    )


def publish_analysis_completed(result: dict[str, Any], channel=None) -> None:
    """Publie le résultat JSON structuré de l'analyse sur RabbitMQ (ao.analysis.completed)."""
    body = json.dumps(result, ensure_ascii=False).encode("utf-8")
    properties = pika.BasicProperties(
        content_type="application/json",
        delivery_mode=2,
    )

    if channel is not None:
        channel.basic_publish(
            exchange=settings.ao_exchange,
            routing_key=settings.ao_analysis_completed_routing_key,
            body=body,
            properties=properties,
        )
        return

    connection = pika.BlockingConnection(_build_connection_parameters())
    try:
        ch = connection.channel()
        setup_rabbitmq_topology(ch)
        ch.basic_publish(
            exchange=settings.ao_exchange,
            routing_key=settings.ao_analysis_completed_routing_key,
            body=body,
            properties=properties,
        )
    finally:
        connection.close()


def _resolve_safe_document_path(raw_path: str | None, is_relative_to_base: bool) -> Path | None:
    if not raw_path:
        return None
    if not is_relative_to_base:
        candidate = Path(raw_path)
        return candidate if candidate.is_file() else None

    base = Path(settings.documents_base_dir).resolve()
    candidate = (base / raw_path).resolve()
    if candidate != base and base not in candidate.parents:
        logger.warning("Chemin de document hors répertoire autorisé ignoré : %s", raw_path)
        return None
    return candidate if candidate.is_file() else None


def _resolve_event_input(payload: dict[str, Any]) -> tuple[bytes | None, str | None]:
    content_b64 = payload.get("contentBase64") or payload.get("content_base64")
    if isinstance(content_b64, str) and content_b64.strip():
        return base64.b64decode(content_b64), None

    explicit_path = payload.get("filePath") or payload.get("file_path") or payload.get("cheminFichier")
    resolved_explicit = _resolve_safe_document_path(explicit_path, is_relative_to_base=False)
    if resolved_explicit is not None:
        return resolved_explicit.read_bytes(), None

    nom_fichier = payload.get("nomFichier") or payload.get("nom_fichier")
    resolved_relative = _resolve_safe_document_path(nom_fichier, is_relative_to_base=True)
    if resolved_relative is not None:
        return resolved_relative.read_bytes(), None

    raw_text = payload.get("texteExtrait") or payload.get("texte_extrait")
    if isinstance(raw_text, str) and raw_text.strip():
        return None, raw_text

    return None, None


def handle_document_uploaded_event(
    payload: dict[str, Any],
    channel=None,
) -> dict[str, Any]:
    """Traite un événement ao.document.uploaded et publie le résultat sur ao.analysis.completed."""
    appel_offre_id = payload.get("appelOffreId") or payload.get("appel_offre_id")
    reference = payload.get("reference")
    document_id = payload.get("documentId") or payload.get("document_id")
    nom_fichier = payload.get("nomFichier") or payload.get("nom_fichier") or "document.pdf"
    doc_type = payload.get("type") or payload.get("document_type")
    is_scanned = bool(payload.get("estScanne", payload.get("est_scanne", False)))

    pdf_bytes, raw_text = _resolve_event_input(payload)

    if pdf_bytes is not None:
        result = analyze_pdf_bytes(
            pdf_bytes=pdf_bytes,
            filename=nom_fichier,
            document_type=doc_type,
            is_scanned=is_scanned,
            document_id=document_id,
            appel_offre_id=appel_offre_id,
            reference=reference,
            store_embedding=True,
        )
    elif raw_text is not None:
        result = analyze_raw_text(
            text=raw_text,
            filename=nom_fichier,
            document_type=doc_type,
            document_id=document_id,
            appel_offre_id=appel_offre_id,
            reference=reference,
            store_embedding=True,
        )
    else:
        logger.warning(
            "Fichier PDF introuvable pour l'événement ao.document.uploaded (reference=%s, documentId=%s, nomFichier=%s).",
            reference,
            document_id,
            nom_fichier,
        )
        result = {
            "status": "SKIPPED_NO_FILE",
            "appel_offre_id": appel_offre_id,
            "reference": reference,
            "document_id": document_id,
            "nom_fichier": nom_fichier,
            "type_document": doc_type,
            "est_scanne": is_scanned,
            "ocr_applique": False,
            "message": f"Fichier PDF '{nom_fichier}' absent sur le disque ou dans le message ; analyse reportée.",
            "analyzed_at": datetime.now(timezone.utc).isoformat(),
        }

    publish_analysis_completed(result, channel=channel)
    return result


def start_consumer(
    on_document_uploaded: Callable[[dict[str, Any]], Any] | None = None,
    stop_event: threading.Event | None = None,
) -> None:
    """Démarre l'écoute de la file RabbitMQ ao.document.uploaded.queue."""
    connection = pika.BlockingConnection(_build_connection_parameters())
    channel = connection.channel()
    setup_rabbitmq_topology(channel)

    handler = on_document_uploaded

    def _callback(ch, method, properties, body: bytes) -> None:
        _ = properties
        try:
            payload = json.loads(body.decode("utf-8"))
            logger.info("Événement reçu sur %s: %s", settings.ao_document_queue, payload)
            if handler is not None:
                handler(payload)
            else:
                handle_document_uploaded_event(payload, channel=ch)
            ch.basic_ack(delivery_tag=method.delivery_tag)
        except Exception as exc:
            logger.exception("Erreur lors du traitement du message RabbitMQ : %s", exc)
            ch.basic_nack(delivery_tag=method.delivery_tag, requeue=False)

    channel.basic_qos(prefetch_count=1)
    channel.basic_consume(queue=settings.ao_document_queue, on_message_callback=_callback)

    try:
        if stop_event is None:
            channel.start_consuming()
        else:
            while not stop_event.is_set():
                connection.process_data_events(time_limit=1.0)
    finally:
        try:
            if connection.is_open:
                connection.close()
        except Exception:
            pass


def start_consumer_in_background() -> tuple[threading.Event, threading.Thread]:
    """Lance le worker RabbitMQ en arrière-plan avec reconnexion résiliente."""
    stop_event = threading.Event()

    def _runner() -> None:
        backoff = 2.0
        while not stop_event.is_set():
            try:
                start_consumer(stop_event=stop_event)
                backoff = 2.0
            except Exception as exc:
                if stop_event.is_set():
                    break
                logger.warning(
                    "Worker RabbitMQ en attente (%s:%s indisponible : %s). Nouvelle tentative dans %.0fs.",
                    settings.rabbitmq_host,
                    settings.rabbitmq_port,
                    exc,
                    backoff,
                )
                stop_event.wait(backoff)
                backoff = min(backoff * 2.0, 30.0)

    thread = threading.Thread(
        target=_runner,
        name="rabbitmq-ao-consumer",
        daemon=True,
    )
    thread.start()
    return stop_event, thread


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO)
    start_consumer()
