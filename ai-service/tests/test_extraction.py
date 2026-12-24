from __future__ import annotations

from app.extraction.extractor import extract_tender_requirements


def test_extract_moroccan_btp_tender_french_document():
    sample_text = """
    AVIS D'APPEL D'OFFRES OUVERT N° AO-2026-045
    Maître d'ouvrage : AREF Casablanca-Settat
    Objet : Construction et équipement d'un complexe sportif à Casablanca

    Règlement de Consultation :
    Qualifications requises :
    - Secteur A - Classe 1
    - Secteur B - Classe 2 ou supérieure
    - Certification ISO 9001:2015

    Exigences techniques :
    - Disposer d'un ingénieur génie civil ayant 5 ans d'expérience minimum
    - Disposer d'une centrale à béton et d'une grue à tour
    - Fournir deux attestations de références similaires en gros œuvre
    - Visite des lieux obligatoire avant le dépôt

    Capacité financière :
    - Chiffre d'affaires annuel minimum exigé : 15 000 000,00 DH
    - Caution provisoire : 250 000,00 DH
    - Estimation du coût des prestations : 22 500 000 DH

    Pièces administratives à fournir :
    1. Déclaration sur l'honneur
    2. Attestation de régularité fiscale datant de moins d'un an
    3. Attestation de la CNSS
    4. Extrait du Registre de Commerce (Modèle J)
    5. Certificat de qualification et de classification
    6. Acte d'engagement et Bordereau des prix - Détail estimatif

    Date limite de dépôt des plis : 30/12/2026 à 10h00
    """

    extracted = extract_tender_requirements(sample_text, document_type="RC")

    assert extracted["document_type"] == "RC"
    assert extracted["reference_ao"] == "AO-2026-045"
    assert "Casablanca" in (extracted["objet"] or "")
    assert "AREF Casablanca-Settat" in (extracted["organisme"] or "")

    assert any("Secteur A" in q for q in extracted["qualifications_requises"])
    assert any("Secteur B" in q for q in extracted["qualifications_requises"])
    assert any("ISO 9001" in q for q in extracted["qualifications_requises"])

    assert any("ingénieur génie civil" in t.lower() for t in extracted["exigences_techniques"])
    assert any("grue" in t.lower() for t in extracted["exigences_techniques"])

    assert extracted["capacite_financiere_min"] == 15_000_000.0
    assert extracted["caution_provisoire"] == 250_000.0
    assert extracted["estimation_cout"] == 22_500_000.0
    assert extracted["capacite_financiere"]["devise"] == "MAD"

    pieces_joined = " | ".join(extracted["pieces_administratives"]).lower()
    assert "honneur" in pieces_joined
    assert "fiscale" in pieces_joined
    assert "cnss" in pieces_joined
    assert "registre" in pieces_joined or "commerce" in pieces_joined
    assert "qualification" in pieces_joined

    assert extracted["date_limite_depot"] == "2026-12-30T10:00:00"
    assert extracted["longueur_texte"] > 100
    assert extracted["matching_payload"]["capaciteFinanciereMin"] == 15_000_000.0
    assert extracted["matching_payload"]["cautionProvisoire"] == 250_000.0


def test_extract_eliminatory_clauses_and_execution_delay():
    text = """
    Délai d'exécution des travaux : 12 mois
    Toute offre ne comportant pas la caution provisoire sera rejetée sous peine d'élimination.
    L'absence de certificat de qualification entraîne l'élimination immédiate du concurrent.
    """
    extracted = extract_tender_requirements(text)
    assert extracted["delai_execution"] == "12 mois"
    assert len(extracted["clauses_eliminatoires"]) == 2


def test_extract_bilingual_arabic_and_french_dates_and_millions():
    text = """
    إعلان عن طلب عروض مفتوح
    المؤهلات المطلوبة : Secteur 5 - Classe 3
    Capacité financière minimale : 4,5 MDH
    الضمان المؤقت : 90 000 DH
    التصريح بالشرف
    شهادة التأهيل والتصنيف
    Date limite de remise des offres : 15 janvier 2027 à 11h30
    """

    extracted = extract_tender_requirements(text)

    assert extracted["capacite_financiere_min"] == 4_500_000.0
    assert extracted["caution_provisoire"] == 90_000.0
    assert extracted["date_limite_depot"] == "2027-01-15T11:30:00"
    assert any("Secteur 5" in q for q in extracted["qualifications_requises"])
    assert any("honneur" in p.lower() for p in extracted["pieces_administratives"])
    assert any("qualification" in p.lower() for p in extracted["pieces_administratives"])


def test_extract_empty_text_returns_clean_structure():
    extracted = extract_tender_requirements("")
    assert extracted["exigences_techniques"] == []
    assert extracted["qualifications_requises"] == []
    assert extracted["pieces_administratives"] == []
    assert extracted["capacite_financiere_min"] is None
    assert extracted["date_limite_depot"] is None
    assert extracted["longueur_texte"] == 0
