import json
import logging
from typing import Callable
import pika
from app.config import settings

logger = logging.getLogger(__name__)


def start_consumer(on_document_uploaded: Callable[[dict], None] | None = None) -> None:
    """Démarre l'écoute de la file RabbitMQ ao.document.uploaded.queue."""
    credentials = pika.PlainCredentials(settings.rabbitmq_user, settings.rabbitmq_pass)
    parameters = pika.ConnectionParameters(
        host=settings.rabbitmq_host,
        port=settings.rabbitmq_port,
        credentials=credentials,
    )
    connection = pika.BlockingConnection(parameters)
    channel = connection.channel()
    channel.queue_declare(queue=settings.ao_document_queue, durable=True)

    def _callback(ch, method, properties, body: bytes) -> None:
        payload = json.loads(body.decode("utf-8"))
        logger.info("Événement reçu sur %s: %s", settings.ao_document_queue, payload)
        if on_document_uploaded is not None:
            on_document_uploaded(payload)
        ch.basic_ack(delivery_tag=method.delivery_tag)

    channel.basic_qos(prefetch_count=1)
    channel.basic_consume(queue=settings.ao_document_queue, on_message_callback=_callback)
    channel.start_consuming()
