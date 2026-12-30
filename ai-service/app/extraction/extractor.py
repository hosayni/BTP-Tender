from __future__ import annotations

import re
import unicodedata
from datetime import datetime
from typing import Any

_FRENCH_MONTHS: dict[str, int] = {
    "janvier": 1,
    "fevrier": 2,
    "mars": 3,
    "avril": 4,
    "mai": 5,
    "juin": 6,
    "juillet": 7,
    "aout": 8,
    "septembre": 9,
    "octobre": 10,
    "novembre": 11,
    "decembre": 12,
}

_ADMIN_DOCUMENT_PATTERNS: list[tuple[str, re.Pattern[str]]] = [
    ("Déclaration sur l'honneur", re.compile(r"d[ée]claration\s+sur\s+l['’]?honneur|التصريح\s+بالشرف", re.IGNORECASE)),
    ("Caution provisoire (attestation de cautionnement)", re.compile(r"caution(?:nement)?\s+provisoire|الضمان\s+المؤقت", re.IGNORECASE)),
    ("Attestation de régularité fiscale", re.compile(r"attestation\s+(?:de\s+r[ée]gularit[ée]\s+)?fiscale|percepteur|شهادة\s+الضرائب", re.IGNORECASE)),
    ("Attestation CNSS", re.compile(r"attestation\s+(?:de\s+la\s+)?cnss|caisse\s+nationale\s+de\s+s[ée]curit[ée]\s+sociale|الصندوق\s+الوطني\s+للضمان\s+الاجتماعي", re.IGNORECASE)),
    ("Extrait du Registre de Commerce (Modèle J)", re.compile(r"registre\s+(?:du\s+|de\s+)?commerce|mod[èe]le\s*j\b|السجل\s+التجاري", re.IGNORECASE)),
    ("Certificat de qualification et de classification BTP", re.compile(r"certificat\s+de\s+qualification(?:\s+et\s+de\s+classification)?|شهادة\s+التأهيل\s+والتصنيف", re.IGNORECASE)),
    ("Pouvoirs et délégation de signature", re.compile(r"(?:pouvoir|d[ée]l[ée]gation)\s+(?:de\s+signature|du\s+soumissionnaire)|statuts\s+de\s+(?:la\s+)?soci[ée]t[ée]", re.IGNORECASE)),
    ("Attestation d'assurance / RC", re.compile(r"attestation\s+d['’]assurance|responsabilit[ée]\s+civile|assurance\s+d[ée]cennale", re.IGNORECASE)),
    ("Acte d'engagement", re.compile(r"acte\s+d['’]engagement|عقد\s+الالتزام", re.IGNORECASE)),
    ("Bordereau des prix - Détail estimatif (BPDE)", re.compile(r"bordereau\s+des\s+prix(?:\s*[-–]\s*d[ée]tail\s+estimatif)?|جدول\s+الأثمان", re.IGNORECASE)),
    ("Règlement de Consultation (RC) paraphé et signé", re.compile(r"r[èe]glement\s+de\s+consultation\s*(?:paraph[ée]|sign[ée]|accept[ée])", re.IGNORECASE)),
    ("Cahier des Prescriptions Spéciales (CPS) paraphé et signé", re.compile(r"(?:cps|cahier\s+des\s+prescriptions\s+sp[ée]ciales)\s*(?:paraph[ée]|sign[ée]|accept[ée])", re.IGNORECASE)),
    ("Bilans comptables / États de synthèse", re.compile(r"bilans?\s+comptables?|[ée]tats?\s+de\s+synth[èe]se|liasse\s+fiscale", re.IGNORECASE)),
    ("Attestations de références techniques", re.compile(r"attestations?\s+de\s+r[ée]f[ée]rences?|r[ée]f[ée]rences\s+techniques", re.IGNORECASE)),
    ("Note méthodologique / Mémoire technique", re.compile(r"(?:note\s+m[ée]thodologique|m[ée]moire\s+technique)", re.IGNORECASE)),
    ("Liste des moyens humains et matériels", re.compile(r"moyens\s+humains\s+et\s+mat[ée]riels|liste\s+du\s+personnel|parc\s+mat[ée]riel", re.IGNORECASE)),
]

_TECH_LINE_KEYWORDS = re.compile(
    r"(?:"
    r"ing[ée]nieur|technicien|conducteur\s+de\s+travaux|chef\s+de\s+chantier|"
    r"mat[ée]riel|engin|centrale\s+[àa]\s+b[ée]ton|grue|pelleteuse|laboratoire|"
    r"norme\s+(?:nm|iso|en|nf)|b[ée]ton\s+arm[ée]|terrassement|vrd|voirie|assainissement|"
    r"gros\s+[œo]uvre|charpente|[ée]tanch[ée]it[ée]|lot\s+technique|d[ée]lai\s+d['’]ex[ée]cution|"
    r"visite\s+des\s+lieux|r[ée]f[ée]rences?\s+similaires?|travaux\s+similaires?|"
    r"moyens\s+humains|moyens\s+mat[ée]riels|méthodologie|plan\s+d['’]assurance\s+qualit[ée]|"
    r"المتطلبات\s+التقنية|المؤهلات\s+التقنية|الوسائل\s+البشرية|المعدات"
    r")",
    re.IGNORECASE,
)

_QUALIF_INLINE_PATTERNS: list[re.Pattern[str]] = [
    re.compile(
        r"(?:Secteur|Activit[ée])\s*[A-Z0-9]+(?:\s*[-,:/]\s*(?:Classe|Cat[ée]gorie)\s*[1-5S](?:\s*(?:ou\s+sup[ée]rieure|minimum))?)?",
        re.IGNORECASE,
    ),
    re.compile(
        r"Qualification[s]?\s*(?:requise[s]?|exig[ée]e[s]?)?\s*[:\-]?\s*[A-Z][0-9]+(?:\s*[-,]\s*[A-Z][0-9]+)*",
        re.IGNORECASE,
    ),
    re.compile(
        r"Classe\s*[1-5S](?:\s*(?:ou\s+sup[ée]rieure|minimum|et\s+plus))?",
        re.IGNORECASE,
    ),
    re.compile(r"Agr[ée]ment\s+[A-Z0-9\-]+", re.IGNORECASE),
    re.compile(r"ISO\s*\d{4,5}(?::\d{4})?", re.IGNORECASE),
]

_ELIMINATORY_RE = re.compile(
    r"(?:"
    r"sous\s+peine\s+d['’](?:[ée]limination|rejet|irrecevabilit[ée])|"
    r"(?:clause|motif|condition)s?\s+[ée]liminatoire[s]?|"
    r"[ée]limination\s+(?:imm[ée]diate|automatique|du\s+concurrent)|"
    r"entraînera\s+le\s+rejet|sera\s+(?:[ée]cart[ée]|rejet[ée]|[ée]limin[ée])|"
    r"تحت\s+طائلة\s+الإقصاء|يقصى\s+كل\s+متنافس"
    r")",
    re.IGNORECASE,
)

_EXECUTION_DELAY_RE = re.compile(
    r"(?:d[ée]lai\s+d['’]ex[ée]cution(?:\s+des\s+travaux)?|مدة\s+الإنجاز)"
    r"\s*(?:est\s+fix[ée]\s+[àa]|[:\-])?\s*"
    r"(\d{1,3}\s*(?:mois|jours?|semaines?|ans?|أشهر|يوما|يوم))",
    re.IGNORECASE,
)

_SECTION_BREAK_RE = re.compile(
    r"^(?:article\s+\d+|chapitre\s+\d+|section\s+\d+|[IVXLCDM]+\.\s+.+|"
    r"(?:exigences?|sp[ée]cifications?|crit[èe]res?|qualifications?|classification|"
    r"capacit[ée]\s+financi[èe]re|caution(?:nement)?\s+provisoire|date\s+limite|"
    r"pi[èe]ces?|dossier\s+(?:administratif|technique|financier)|estimation)[^:\n]{0,40}:\s*$)",
    re.IGNORECASE,
)


def _strip_accents(value: str) -> str:
    normalized = unicodedata.normalize("NFKD", value)
    return "".join(ch for ch in normalized if not unicodedata.combining(ch))


def _deduplicate(items: list[str]) -> list[str]:
    seen: set[str] = set()
    result: list[str] = []
    for item in items:
        cleaned = re.sub(r"^[\s\-•*·▪◦►\d.)]+", "", item).strip(" \t\r\n;:")
        if len(cleaned) < 3:
            continue
        key = _strip_accents(cleaned).lower()
        if key not in seen:
            seen.add(key)
            result.append(cleaned)
    return result


def _parse_moroccan_amount(raw_num: str, unit: str | None = None) -> float | None:
    """Convertit un montant marocain ('1 500 000,00', '2,5 MDH', '80.000') en float MAD."""
    if not raw_num:
        return None
    cleaned = raw_num.replace("\u00a0", " ").replace(" ", "").strip()
    if not cleaned:
        return None

    if "," in cleaned and "." in cleaned:
        if cleaned.rfind(",") > cleaned.rfind("."):
            cleaned = cleaned.replace(".", "").replace(",", ".")
        else:
            cleaned = cleaned.replace(",", "")
    elif "," in cleaned:
        parts = cleaned.split(",")
        if len(parts) == 2 and len(parts[1]) <= 2:
            cleaned = f"{parts[0]}.{parts[1]}"
        else:
            cleaned = cleaned.replace(",", "")
    elif "." in cleaned:
        parts = cleaned.split(".")
        if len(parts) > 2 or (len(parts) == 2 and len(parts[1]) == 3):
            cleaned = cleaned.replace(".", "")

    try:
        value = float(cleaned)
    except ValueError:
        return None

    unit_norm = (unit or "").lower()
    if "mdh" in unit_norm or "million" in unit_norm:
        value *= 1_000_000.0
    elif "kdh" in unit_norm or "mille" in unit_norm:
        value *= 1_000.0

    return round(value, 2)


def _extract_amount_for_patterns(
    text: str, patterns: list[re.Pattern[str]]
) -> tuple[float | None, str | None]:
    for pattern in patterns:
        match = pattern.search(text)
        if match:
            raw_num = match.group("amount")
            unit = match.groupdict().get("unit")
            amount = _parse_moroccan_amount(raw_num, unit)
            if amount is not None:
                return amount, match.group(0).strip()
    return None, None


def _extract_section_items(
    lines: list[str],
    header_pattern: re.Pattern[str],
    max_lines: int = 18,
) -> list[str]:
    """Extrait les éléments listés sous une rubrique donnée jusqu'à la prochaine section."""
    collected: list[str] = []
    in_section = False
    empty_streak = 0

    for line in lines:
        stripped = line.strip()
        if not in_section:
            if header_pattern.search(stripped):
                in_section = True
                empty_streak = 0
                after_colon = stripped.split(":", 1)[1].strip() if ":" in stripped else ""
                if after_colon and len(after_colon) > 3:
                    for part in re.split(r"[;|]", after_colon):
                        if part.strip():
                            collected.append(part.strip())
            continue

        if not stripped:
            empty_streak += 1
            if empty_streak >= 2 and collected:
                break
            continue

        empty_streak = 0
        if _SECTION_BREAK_RE.match(stripped) and collected:
            break

        if len(stripped) > 220:
            break

        collected.append(stripped)
        if len(collected) >= max_lines:
            break

    return _deduplicate(collected)


def _extract_deadline(text: str) -> tuple[str | None, str | None]:
    """Extrait et normalise la date limite de dépôt (ISO-8601 + texte brut)."""
    context_re = re.compile(
        r"(?:date\s+limite(?:\s+de\s+(?:d[ée]p[ôo]t|remise(?:\s+des\s+(?:plis|offres))?))?|"
        r"remise\s+des\s+(?:plis|offres)|ouverture\s+des\s+plis|"
        r"au\s+plus\s+tard\s+le|avant\s+le|"
        r"آخر\s+أجل(?:\s+لإيداع\s+الملفات)?|تاريخ\s+فتح\s+الأظرفة)"
        r"[^\n\r]{0,120}",
        re.IGNORECASE,
    )

    candidates = [m.group(0) for m in context_re.finditer(text)]
    if not candidates:
        candidates = [text]

    iso_re = re.compile(r"(\d{4}-\d{2}-\d{2})(?:[T\s](\d{2}:\d{2}(?::\d{2})?))?")
    numeric_re = re.compile(
        r"(\d{1,2})[/.\-](\d{1,2})[/.\-](\d{4})"
        r"(?:\s*(?:[àa]|على\s+الساعة|,)?\s*(\d{1,2})\s*[hH:]\s*(\d{2}))?"
    )
    french_re = re.compile(
        r"(\d{1,2})\s+([A-Za-zÀ-ÿ]+)\s+(\d{4})"
        r"(?:\s*(?:[àa])?\s*(\d{1,2})\s*[hH:]\s*(\d{2}))?",
        re.IGNORECASE,
    )

    for snippet in candidates:
        iso_match = iso_re.search(snippet)
        if iso_match:
            date_part = iso_match.group(1)
            time_part = iso_match.group(2)
            if time_part:
                if len(time_part) == 5:
                    time_part = f"{time_part}:00"
                return f"{date_part}T{time_part}", iso_match.group(0).strip()
            return date_part, iso_match.group(0).strip()

        num_match = numeric_re.search(snippet)
        if num_match:
            day, month, year = int(num_match.group(1)), int(num_match.group(2)), int(num_match.group(3))
            hour = int(num_match.group(4)) if num_match.group(4) else None
            minute = int(num_match.group(5)) if num_match.group(5) else 0
            try:
                if hour is not None:
                    dt = datetime(year, month, day, hour, minute, 0)
                    return dt.isoformat(), num_match.group(0).strip()
                dt = datetime(year, month, day)
                return dt.date().isoformat(), num_match.group(0).strip()
            except ValueError:
                pass

        fr_match = french_re.search(snippet)
        if fr_match:
            day = int(fr_match.group(1))
            month_name = _strip_accents(fr_match.group(2)).lower()
            month = _FRENCH_MONTHS.get(month_name)
            year = int(fr_match.group(3))
            if month:
                hour = int(fr_match.group(4)) if fr_match.group(4) else None
                minute = int(fr_match.group(5)) if fr_match.group(5) else 0
                try:
                    if hour is not None:
                        dt = datetime(year, month, day, hour, minute, 0)
                        return dt.isoformat(), fr_match.group(0).strip()
                    dt = datetime(year, month, day)
                    return dt.date().isoformat(), fr_match.group(0).strip()
                except ValueError:
                    pass

    return None, None


def _infer_document_type(text: str, explicit_type: str | None) -> str | None:
    if explicit_type and explicit_type.strip():
        return explicit_type.strip().upper()
    lower = _strip_accents(text).lower()
    if "reglement de consultation" in lower or "règlement de consultation" in text.lower():
        return "RC"
    if "cahier des prescriptions speciales" in lower:
        return "CPS"
    if "avis d'appel d'offres" in lower or "avis d appel d offres" in lower:
        return "AVIS"
    return None


def _extract_metadata_field(text: str, patterns: list[re.Pattern[str]]) -> str | None:
    for pattern in patterns:
        match = pattern.search(text)
        if match:
            value = match.group(1).strip(" \t\r\n:;-")
            if value:
                return value
    return None


def extract_tender_requirements(
    raw_text: str,
    document_type: str | None = None,
) -> dict[str, Any]:
    """Extrait en JSON structuré les exigences techniques, qualifications, capacité financière, pièces et date limite."""
    text = (raw_text or "").strip()
    lines = text.splitlines()

    tech_header = re.compile(
        r"(?:exigences?\s+techniques?|sp[ée]cifications?\s+techniques?|crit[èe]res?\s+techniques?|"
        r"moyens\s+(?:techniques|humains\s+et\s+mat[ée]riels)|المتطلبات\s+التقنية)",
        re.IGNORECASE,
    )
    qualif_header = re.compile(
        r"(?:qualifications?\s*(?:et\s+classifications?)?\s*(?:requises?|exig[ée]es?)?|"
        r"classification\s*(?:requise|exig[ée]e)?|المؤهلات\s+المطلوبة)",
        re.IGNORECASE,
    )
    pieces_header = re.compile(
        r"(?:pi[èe]ces?\s+(?:administratives?\s+)?(?:exig[ée]es?|[àa]\s+fournir)|"
        r"dossier\s+administratif(?:\s+et\s+technique)?|contenu\s+des\s+dossiers|"
        r"الوثائق\s+(?:الإدارية\s+)?المطلوبة)",
        re.IGNORECASE,
    )

    exigences_techniques = _extract_section_items(lines, tech_header)
    for line in lines:
        stripped = line.strip()
        if 8 <= len(stripped) <= 220 and _TECH_LINE_KEYWORDS.search(stripped):
            exigences_techniques.append(stripped)
    exigences_techniques = _deduplicate(exigences_techniques)

    qualifications_requises = _extract_section_items(lines, qualif_header)
    for pattern in _QUALIF_INLINE_PATTERNS:
        for match in pattern.finditer(text):
            qualifications_requises.append(match.group(0).strip())
    qualifications_requises = _deduplicate(qualifications_requises)

    pieces_administratives = _extract_section_items(lines, pieces_header)
    for label, pattern in _ADMIN_DOCUMENT_PATTERNS:
        if pattern.search(text):
            pieces_administratives.append(label)
    pieces_administratives = _deduplicate(pieces_administratives)

    ca_min, ca_snippet = _extract_amount_for_patterns(
        text,
        [
            re.compile(
                r"(?:chiffre\s+d['’]affaires(?:\s+annuel)?(?:\s+(?:moyen|minimum|minimal|requis|exig[ée]))?|"
                r"capacit[ée]\s+financi[èe]re(?:\s+(?:minimale|requise|exig[ée]e))?|"
                r"رقم\s+المعاملات(?:\s+الأدنى)?)"
                r"[^\d\n\r]{0,35}(?P<amount>\d[\d\s.,]*)(?:\s*(?P<unit>MDH|kDH|millions?\s+de\s+dirhams?|DH|MAD|dirhams?))?",
                re.IGNORECASE,
            )
        ],
    )
    caution_prov, caution_snippet = _extract_amount_for_patterns(
        text,
        [
            re.compile(
                r"(?:caution(?:nement)?\s+provisoire|الضمان\s+المؤقت)"
                r"[^\d\n\r]{0,35}(?P<amount>\d[\d\s.,]*)(?:\s*(?P<unit>MDH|kDH|millions?\s+de\s+dirhams?|DH|MAD|dirhams?))?",
                re.IGNORECASE,
            )
        ],
    )
    estimation_cout, estimation_snippet = _extract_amount_for_patterns(
        text,
        [
            re.compile(
                r"(?:estimation\s+(?:du\s+co[ûu]t|des\s+co[ûu]ts|des\s+travaux|des\s+prestations)|montant\s+estim[ée]|التكلفة\s+التقديرية)"
                r"[^\d\n\r]{0,35}(?P<amount>\d[\d\s.,]*)(?:\s*(?P<unit>MDH|kDH|millions?\s+de\s+dirhams?|DH|MAD|dirhams?))?",
                re.IGNORECASE,
            )
        ],
    )

    exigences_financieres = _deduplicate(
        [s for s in (ca_snippet, caution_snippet, estimation_snippet) if s]
    )

    date_limite_depot, date_limite_brute = _extract_deadline(text)

    reference_ao = _extract_metadata_field(
        text,
        [
            re.compile(
                r"(?:appel\s+d['’]offres(?:\s+ouvert)?(?:\s+sur\s+offres?\s+de\s+prix)?\s*(?:n°|num[ée]ro)?|r[ée]f[ée]rence)\s*[:\-]?\s*((?=[^\n\r]*\d)[A-Z0-9/\-_]{3,40})",
                re.IGNORECASE,
            ),
        ],
    )
    objet = _extract_metadata_field(
        text,
        [re.compile(r"(?:objet(?:\s+du\s+march[ée])?|الموضوع)\s*[:\-]\s*([^\n\r]{5,240})", re.IGNORECASE)],
    )
    organisme = _extract_metadata_field(
        text,
        [re.compile(r"(?:ma[îi]tre\s+d['’]ouvrage|organisme|administration|صاحب\s+المشروع)\s*[:\-]\s*([^\n\r]{3,160})", re.IGNORECASE)],
    )

    inferred_type = _infer_document_type(text, document_type)

    clauses_eliminatoires = _deduplicate(
        [
            line.strip()
            for line in lines
            if 8 <= len(line.strip()) <= 260 and _ELIMINATORY_RE.search(line)
        ]
    )

    delay_match = _EXECUTION_DELAY_RE.search(text)
    delai_execution = delay_match.group(1).strip() if delay_match else None

    matching_payload = {
        "qualificationsRequises": qualifications_requises,
        "capaciteFinanciereMin": ca_min,
        "cautionProvisoire": caution_prov,
        "piecesExigees": pieces_administratives,
    }

    return {
        "document_type": inferred_type,
        "reference_ao": reference_ao,
        "objet": objet,
        "organisme": organisme,
        "delai_execution": delai_execution,
        "exigences_techniques": exigences_techniques,
        "qualifications_requises": qualifications_requises,
        "qualifications": qualifications_requises,
        "capacite_financiere": {
            "chiffre_affaires_min": ca_min,
            "caution_provisoire": caution_prov,
            "estimation_cout": estimation_cout,
            "devise": "MAD",
            "exigences_financieres": exigences_financieres,
        },
        "capacite_financiere_min": ca_min,
        "caution_provisoire": caution_prov,
        "estimation_cout": estimation_cout,
        "pieces_administratives": pieces_administratives,
        "pieces_dossier": pieces_administratives,
        "clauses_eliminatoires": clauses_eliminatoires,
        "date_limite_depot": date_limite_depot,
        "date_limite_brute": date_limite_brute,
        "matching_payload": matching_payload,
        "longueur_texte": len(text),
        "extraction_mode": "heuristic_nlp",
    }
