"""Module de consommation et publication des événements RabbitMQ."""

from app.messaging.consumer import (
    handle_document_uploaded_event,
    publish_analysis_completed,
    setup_rabbitmq_topology,
    start_consumer,
    start_consumer_in_background,
)

__all__ = [
    "handle_document_uploaded_event",
    "publish_analysis_completed",
    "setup_rabbitmq_topology",
    "start_consumer",
    "start_consumer_in_background",
]
