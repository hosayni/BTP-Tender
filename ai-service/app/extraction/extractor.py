from typing import Any


def extract_tender_requirements(raw_text: str) -> dict[str, Any]:
    """Extrait les critères techniques, qualifications et pièces demandées depuis le texte d'un AO."""
    return {
        "qualifications": [],
        "caution_provisoire": None,
        "estimation_cout": None,
        "pieces_dossier": [],
        "longueur_texte": len(raw_text or ""),
    }
