import { initializeApp, getApps } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore, Firestore } from "firebase-admin/firestore";
import { getMessaging, MulticastMessage } from "firebase-admin/messaging";
import * as logger from "firebase-functions/logger";

export const SAFEHER_DATABASE_ID =
  process.env.SAFEHER_FIRESTORE_DATABASE_ID ||
  "ai-studio-android-safeher-b519f8cc-8aa9-47b4-bc11-697107237f02";

if (getApps().length === 0) {
  initializeApp();
}

export function getSafeHerDb(): Firestore {
  return getFirestore(SAFEHER_DATABASE_ID);
}

export type NotificationCategory =
  | "SOS"
  | "LOCATION_SHARE"
  | "ASSISTANCE_REQUEST"
  | "COMMUNITY"
  | "SYSTEM"
  | "SAFETY";

export type NotificationSeverity = "LOW" | "MEDIUM" | "HIGH" | "CRITICAL";

export interface DispatchPushInput {
  recipientUid: string;
  notificationId: string;
  title: string;
  body: string;
  category: NotificationCategory;
  severity: NotificationSeverity;
  route: string;
  incidentId?: string;
  requestId?: string;
}

export interface DispatchPushResult {
  status: "SENT_TO_PROVIDER" | "FAILED" | "UNAVAILABLE" | "SKIPPED_DUPLICATE";
  sentCount: number;
  failedCount: number;
  prunedTokenCount: number;
}

const INVALID_TOKEN_CODES = new Set([
  "messaging/registration-token-not-registered",
  "messaging/invalid-registration-token",
]);

function sanitizeId(raw: string): string {
  const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128);
  return cleaned.length > 0 ? cleaned : `notif_${Date.now()}`;
}

function sanitizePlainText(raw: string, maxLen: number): string {
  return raw.replace(/<[^>]*>/g, "").trim().slice(0, maxLen);
}

/**
 * Resolves a verified Firebase Auth UID from a guardian's linked UID or email address.
 * Never exposes PII in logs; returns null if the email has no SafeHer Firebase Auth account.
 */
export async function resolveRecipientUid(
  guardianUid?: string,
  email?: string
): Promise<string | null> {
  if (guardianUid && /^[a-zA-Z0-9_-]{1,128}$/.test(guardianUid.trim())) {
    return guardianUid.trim();
  }
  const cleanEmail = (email || "").trim().toLowerCase();
  if (!cleanEmail || !cleanEmail.includes("@")) {
    return null;
  }
  try {
    const userRecord = await getAuth().getUserByEmail(cleanEmail);
    return userRecord.uid;
  } catch {
    return null;
  }
}

/**
 * Resolves all unique SafeHer recipient UIDs linked to a user's trusted guardians subcollection.
 */
export async function resolveLinkedGuardianUids(ownerUid: string): Promise<string[]> {
  const db = getSafeHerDb();
  const snap = await db.collection("users").doc(ownerUid).collection("guardians").get();
  const uidSet = new Set<string>();

  await Promise.all(
    snap.docs.map(async (doc) => {
      const data = doc.data();
      const resolved = await resolveRecipientUid(
        typeof data.guardianUid === "string" ? data.guardianUid : undefined,
        typeof data.email === "string" ? data.email : undefined
      );
      if (resolved && resolved !== ownerUid) {
        uidSet.add(resolved);
      }
    })
  );

  return Array.from(uidSet);
}

/**
 * Writes an idempotent owner-private notification ledger record and dispatches FCM push
 * notifications to every registered Android/iOS device token under `users/{uid}/fcm_tokens`.
 *
 * Honesty contract:
 * - Never writes `DELIVERED` from the server; only writes `SENT_TO_PROVIDER`, `UNAVAILABLE`, or `FAILED`.
 * - Prunes unregistered/invalid tokens automatically so subsequent SOS dispatches remain fast.
 */
export async function dispatchPushToUser(
  input: DispatchPushInput
): Promise<DispatchPushResult> {
  const db = getSafeHerDb();
  const notifId = sanitizeId(input.notificationId);
  const title = sanitizePlainText(input.title, 120) || "SafeHer Alert";
  const body = sanitizePlainText(input.body, 500) || "Safety update received.";

  const notifRef = db
    .collection("users")
    .doc(input.recipientUid)
    .collection("notifications")
    .doc(notifId);

  // Idempotency guard: if this exact notification ID was already processed, skip duplicate fan-out
  const existing = await notifRef.get();
  if (existing.exists) {
    const existingStatus = existing.get("status");
    if (existingStatus === "SENT_TO_PROVIDER" || existingStatus === "ACKNOWLEDGED") {
      return {
        status: "SKIPPED_DUPLICATE",
        sentCount: 0,
        failedCount: 0,
        prunedTokenCount: 0,
      };
    }
  }

  const baseRecord: Record<string, unknown> = {
    title,
    body,
    category: input.category,
    severity: input.severity,
    status: "QUEUED",
    read: false,
    createdAt: FieldValue.serverTimestamp(),
  };
  if (input.incidentId) {
    baseRecord.incidentId = sanitizeId(input.incidentId);
  }
  if (input.requestId) {
    baseRecord.requestId = sanitizeId(input.requestId);
  }

  await notifRef.set(baseRecord, { merge: false });

  const tokenSnap = await db
    .collection("users")
    .doc(input.recipientUid)
    .collection("fcm_tokens")
    .get();

  const tokenDocs = tokenSnap.docs.filter((doc) => {
    const token = doc.get("token");
    return typeof token === "string" && token.trim().length >= 20;
  });

  if (tokenDocs.length === 0) {
    await notifRef.update({
      status: "UNAVAILABLE",
      failureReason: "Recipient has no registered SafeHer push notification devices.",
    });
    return {
      status: "UNAVAILABLE",
      sentCount: 0,
      failedCount: 0,
      prunedTokenCount: 0,
    };
  }

  const tokens = tokenDocs.map((doc) => String(doc.get("token")).trim());
  const isSos = input.category === "SOS" || input.severity === "CRITICAL";
  const dataPayload: Record<string, string> = {
    notificationId: notifId,
    category: input.category,
    severity: input.severity,
    route: input.route,
    title,
    body,
  };
  if (input.incidentId) {
    dataPayload.incidentId = sanitizeId(input.incidentId);
  }
  if (input.requestId) {
    dataPayload.requestId = sanitizeId(input.requestId);
  }

  const message: MulticastMessage = {
    tokens,
    notification: {
      title,
      body,
    },
    data: dataPayload,
    android: {
      priority: "high",
      notification: {
        channelId: isSos ? "safeher_emergency_alerts" : "safeher_safety_alerts",
        priority: isSos ? "max" : "high",
        visibility: "private",
        defaultSound: true,
      },
    },
    apns: {
      headers: {
        "apns-priority": "10",
        "apns-push-type": "alert",
      },
      payload: {
        aps: {
          alert: { title, body },
          sound: "default",
          badge: 1,
          "interruption-level": isSos ? "time-sensitive" : "active",
        },
      },
    },
  };

  try {
    const response = await getMessaging().sendEachForMulticast(message);
    let prunedTokenCount = 0;
    const failureReasons: string[] = [];

    const deletePromises: Promise<unknown>[] = [];
    response.responses.forEach((res, idx) => {
      if (!res.success && res.error) {
        const code = res.error.code || "unknown_error";
        if (INVALID_TOKEN_CODES.has(code)) {
          prunedTokenCount += 1;
          deletePromises.push(tokenDocs[idx].ref.delete());
        } else {
          failureReasons.push(code);
        }
      }
    });

    if (deletePromises.length > 0) {
      await Promise.allSettled(deletePromises);
    }

    if (response.successCount > 0) {
      await notifRef.update({
        status: "SENT_TO_PROVIDER",
      });
      return {
        status: "SENT_TO_PROVIDER",
        sentCount: response.successCount,
        failedCount: response.failureCount,
        prunedTokenCount,
      };
    }

    const summaryReason = sanitizePlainText(
      failureReasons.length > 0
        ? `FCM provider rejected dispatch: ${Array.from(new Set(failureReasons)).join(", ")}`
        : "All registered device tokens were expired and removed.",
      240
    );
    await notifRef.update({
      status: "FAILED",
      failureReason: summaryReason,
    });
    return {
      status: "FAILED",
      sentCount: 0,
      failedCount: response.failureCount,
      prunedTokenCount,
    };
  } catch (err) {
    logger.error("FCM multicast dispatch error", {
      category: input.category,
      notificationId: notifId,
      error: err instanceof Error ? err.name : "DispatchError",
    });
    await notifRef.update({
      status: "FAILED",
      failureReason: sanitizePlainText(
        err instanceof Error ? err.message : "FCM dispatch failed.",
        240
      ),
    });
    return {
      status: "FAILED",
      sentCount: 0,
      failedCount: tokens.length,
      prunedTokenCount: 0,
    };
  }
}
