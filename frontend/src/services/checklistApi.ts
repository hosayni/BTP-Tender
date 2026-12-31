import type {
  ChecklistDossier,
  GenererChecklistPayload,
} from "../types/checklist";
import { API_BASE_URL, buildApiHeaders, parseApiError } from "./entrepriseApi";

export async function fetchChecklistsByEntreprise(
  entrepriseId: number
): Promise<ChecklistDossier[]> {
  const response = await fetch(
    `${API_BASE_URL}/checklists/entreprises/${entrepriseId}`,
    {
      headers: buildApiHeaders(),
    }
  );
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de charger les checklists"
    );
  }
  return response.json() as Promise<ChecklistDossier[]>;
}

export async function genererChecklist(
  payload: GenererChecklistPayload
): Promise<ChecklistDossier> {
  const response = await fetch(`${API_BASE_URL}/checklists/generer`, {
    method: "POST",
    headers: buildApiHeaders(true),
    body: JSON.stringify(payload),
  });
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de générer la checklist"
    );
  }
  return response.json() as Promise<ChecklistDossier>;
}

export async function marquerPiecePrete(
  checklistId: number,
  itemId: number
): Promise<ChecklistDossier> {
  const response = await fetch(
    `${API_BASE_URL}/checklists/${checklistId}/items/${itemId}/prete`,
    {
      method: "PATCH",
      headers: buildApiHeaders(),
    }
  );
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de mettre à jour la pièce"
    );
  }
  return response.json() as Promise<ChecklistDossier>;
}
