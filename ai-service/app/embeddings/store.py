import psycopg2
from app.config import settings


def get_db_connection():
    """Ouvre une connexion PostgreSQL (pgvector)."""
    return psycopg2.connect(
        host=settings.postgres_host,
        port=settings.postgres_port,
        dbname=settings.postgres_db,
        user=settings.postgres_user,
        password=settings.postgres_password,
    )


def save_document_embedding(document_id: int, embedding: list[float]) -> None:
    """Squelette de persistance d'un vecteur d'embedding dans PostgreSQL/pgvector."""
    _ = (document_id, embedding)
