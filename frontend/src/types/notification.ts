export type TypeNotification =
  | "ECHEANCE_AO"
  | "EXPIRATION_DOCUMENT"
  | "NOUVEL_AO";

export interface NotificationItem {
  id: number;
  utilisateurId: number | null;
  entrepriseId: number;
  type: TypeNotification;
  message: string;
  dateEnvoi: string;
  lue: boolean;
  critique: boolean;
}

export interface VerificationAlertesResult {
  notificationsCreees: number;
  dateVerification: string;
}
