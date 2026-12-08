from fastapi import FastAPI

app = FastAPI(
    title="BTP-Tender AI Service",
    description="Service d'OCR, extraction d'informations et embeddings pgvector pour les appels d'offres BTP",
    version="0.1.0",
)


@app.get("/health")
def health() -> dict[str, str]:
    return {"status": "ok", "service": "btp-tender-ai-service"}
