import type {
  NotificationItem,
  VerificationAlertesResult,
} from "../types/notification";
import { API_BASE_URL, buildApiHeaders, parseApiError } from "./entrepriseApi";

export async function fetchNotifications(
  entrepriseId: number
): Promise<NotificationItem[]> {
  const response = await fetch(
    `${API_BASE_URL}/notifications?entrepriseId=${entrepriseId}`,
    {
      headers: buildApiHeaders(),
    }
  );
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de charger les notifications"
    );
  }
  return response.json() as Promise<NotificationItem[]>;
}

export async function marquerNotificationLue(
  id: number
): Promise<NotificationItem> {
  const response = await fetch(`${API_BASE_URL}/notifications/${id}/lue`, {
    method: "PATCH",
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de marquer la notification comme lue"
    );
  }
  return response.json() as Promise<NotificationItem>;
}

export async function verifierAlertesMaintenant(): Promise<VerificationAlertesResult> {
  const response = await fetch(`${API_BASE_URL}/notifications/verifier-alertes`, {
    method: "POST",
    headers: buildApiHeaders(),
  });
  if (!response.ok) {
    throw await parseApiError(
      response,
      "Impossible de vérifier les alertes"
    );
  }
  return response.json() as Promise<VerificationAlertesResult>;
}
