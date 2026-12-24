import type { ExigencesAOPayload, ResultatMatching } from "../types/matching";
import { API_BASE_URL, buildApiHeaders, parseApiError } from "./entrepriseApi";

export async function analyserMatching(
  entrepriseId: number,
  aoId: number,
  exigences?: ExigencesAOPayload
): Promise<ResultatMatching> {
  const hasExigences =
    exigences !== undefined &&
    ((exigences.qualificationsRequises?.length ?? 0) > 0 ||
      exigences.capaciteFinanciereMin != null ||
      exigences.cautionProvisoire != null ||
      (exigences.piecesExigees?.length ?? 0) > 0);

  const response = await fetch(`${API_BASE_URL}/matching/${entrepriseId}/${aoId}`, {
    method: "POST",
    headers: buildApiHeaders(hasExigences),
    body: hasExigences ? JSON.stringify(exigences) : undefined,
  });

  if (!response.ok) {
    throw await parseApiError(response, "Impossible de lancer l'analyse de matching");
  }
  return response.json() as Promise<ResultatMatching>;
}

export async function fetchMatchingHistory(
  entrepriseId: number
): Promise<ResultatMatching[]> {
  const response = await fetch(`${API_BASE_URL}/matching/entreprises/${entrepriseId}`, {
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger l'historique des matchings");
  }
  return response.json() as Promise<ResultatMatching[]>;
}

export async function fetchMatchingDetail(
  entrepriseId: number,
  matchingId: number
): Promise<ResultatMatching> {
  const response = await fetch(
    `${API_BASE_URL}/matching/entreprises/${entrepriseId}/${matchingId}`,
    {
      headers: buildApiHeaders(),
    }
  );
  if (!response.ok) {
    throw await parseApiError(response, "Impossible de charger le détail du matching");
  }
  return response.json() as Promise<ResultatMatching>;
}
