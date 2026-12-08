import os
from dataclasses import dataclass


@dataclass(frozen=True)
class Settings:
    postgres_host: str = os.getenv("POSTGRES_HOST", "localhost")
    postgres_port: int = int(os.getenv("POSTGRES_PORT", "5432"))
    postgres_db: str = os.getenv("POSTGRES_DB", "btp_tender")
    postgres_user: str = os.getenv("POSTGRES_USER", "btp_user")
    postgres_password: str = os.getenv("POSTGRES_PASSWORD", "btp_password")

    rabbitmq_host: str = os.getenv("RABBITMQ_HOST", "localhost")
    rabbitmq_port: int = int(os.getenv("RABBITMQ_PORT", "5672"))
    rabbitmq_user: str = os.getenv("RABBITMQ_USER", "guest")
    rabbitmq_pass: str = os.getenv("RABBITMQ_PASS", "guest")
    ao_document_queue: str = os.getenv("AO_DOCUMENT_QUEUE", "ao.document.uploaded.queue")


settings = Settings()
