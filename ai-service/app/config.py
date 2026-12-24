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
    ao_exchange: str = os.getenv("RABBITMQ_AO_EXCHANGE", "btp.ao.exchange")
    ao_document_queue: str = os.getenv("AO_DOCUMENT_QUEUE", "ao.document.uploaded.queue")
    ao_document_routing_key: str = os.getenv("AO_DOCUMENT_ROUTING_KEY", "ao.document.uploaded")
    ao_analysis_completed_queue: str = os.getenv(
        "AO_ANALYSIS_COMPLETED_QUEUE", "ao.analysis.completed"
    )
    ao_analysis_completed_routing_key: str = os.getenv(
        "AO_ANALYSIS_COMPLETED_ROUTING_KEY", "ao.analysis.completed"
    )
    rabbitmq_consumer_enabled: bool = (
        os.getenv("RABBITMQ_CONSUMER_ENABLED", "true").lower() == "true"
    )

    ocr_languages: str = os.getenv("OCR_LANGUAGES", "fra+ara")
    ocr_fallback_language: str = os.getenv("OCR_FALLBACK_LANGUAGE", "fra")
    ocr_dpi: int = int(os.getenv("OCR_DPI", "250"))
    ocr_min_alnum_chars: int = int(os.getenv("OCR_MIN_ALNUM_CHARS", "10"))

    documents_base_dir: str = os.getenv("DOCUMENTS_BASE_DIR", "./documents")
    embedding_dim: int = int(os.getenv("EMBEDDING_DIM", "384"))
    embedding_chunk_size: int = int(os.getenv("EMBEDDING_CHUNK_SIZE", "1200"))
    embedding_chunk_overlap: int = int(os.getenv("EMBEDDING_CHUNK_OVERLAP", "150"))


settings = Settings()
