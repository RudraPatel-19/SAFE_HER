"use strict";
var __createBinding = (this && this.__createBinding) || (Object.create ? (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    var desc = Object.getOwnPropertyDescriptor(m, k);
    if (!desc || ("get" in desc ? !m.__esModule : desc.writable || desc.configurable)) {
      desc = { enumerable: true, get: function() { return m[k]; } };
    }
    Object.defineProperty(o, k2, desc);
}) : (function(o, m, k, k2) {
    if (k2 === undefined) k2 = k;
    o[k2] = m[k];
}));
var __setModuleDefault = (this && this.__setModuleDefault) || (Object.create ? (function(o, v) {
    Object.defineProperty(o, "default", { enumerable: true, value: v });
}) : function(o, v) {
    o["default"] = v;
});
var __importStar = (this && this.__importStar) || (function () {
    var ownKeys = function(o) {
        ownKeys = Object.getOwnPropertyNames || function (o) {
            var ar = [];
            for (var k in o) if (Object.prototype.hasOwnProperty.call(o, k)) ar[ar.length] = k;
            return ar;
        };
        return ownKeys(o);
    };
    return function (mod) {
        if (mod && mod.__esModule) return mod;
        var result = {};
        if (mod != null) for (var k = ownKeys(mod), i = 0; i < k.length; i++) if (k[i] !== "default") __createBinding(result, mod, k[i]);
        __setModuleDefault(result, mod);
        return result;
    };
})();
Object.defineProperty(exports, "__esModule", { value: true });
exports.SAFEHER_DATABASE_ID = void 0;
exports.getSafeHerDb = getSafeHerDb;
exports.resolveRecipientUid = resolveRecipientUid;
exports.resolveLinkedGuardianUids = resolveLinkedGuardianUids;
exports.dispatchPushToUser = dispatchPushToUser;
const app_1 = require("firebase-admin/app");
const auth_1 = require("firebase-admin/auth");
const firestore_1 = require("firebase-admin/firestore");
const messaging_1 = require("firebase-admin/messaging");
const logger = __importStar(require("firebase-functions/logger"));
exports.SAFEHER_DATABASE_ID = process.env.SAFEHER_FIRESTORE_DATABASE_ID ||
    "ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99";
if ((0, app_1.getApps)().length === 0) {
    (0, app_1.initializeApp)();
}
function getSafeHerDb() {
    return (0, firestore_1.getFirestore)(exports.SAFEHER_DATABASE_ID);
}
const INVALID_TOKEN_CODES = new Set([
    "messaging/registration-token-not-registered",
    "messaging/invalid-registration-token",
]);
function sanitizeId(raw) {
    const cleaned = raw.replace(/[^a-zA-Z0-9_-]/g, "_").slice(0, 128);
    return cleaned.length > 0 ? cleaned : `notif_${Date.now()}`;
}
function sanitizePlainText(raw, maxLen) {
    return raw.replace(/<[^>]*>/g, "").trim().slice(0, maxLen);
}
/**
 * Resolves a verified Firebase Auth UID from a guardian's linked UID or email address.
 * Never exposes PII in logs; returns null if the email has no SafeHer Firebase Auth account.
 */
async function resolveRecipientUid(guardianUid, email) {
    if (guardianUid && /^[a-zA-Z0-9_-]{1,128}$/.test(guardianUid.trim())) {
        return guardianUid.trim();
    }
    const cleanEmail = (email || "").trim().toLowerCase();
    if (!cleanEmail || !cleanEmail.includes("@")) {
        return null;
    }
    try {
        const userRecord = await (0, auth_1.getAuth)().getUserByEmail(cleanEmail);
        return userRecord.uid;
    }
    catch {
        return null;
    }
}
/**
 * Resolves all unique SafeHer recipient UIDs linked to a user's trusted guardians subcollection.
 */
async function resolveLinkedGuardianUids(ownerUid) {
    const db = getSafeHerDb();
    const snap = await db.collection("users").doc(ownerUid).collection("guardians").get();
    const uidSet = new Set();
    await Promise.all(snap.docs.map(async (doc) => {
        const data = doc.data();
        const resolved = await resolveRecipientUid(typeof data.guardianUid === "string" ? data.guardianUid : undefined, typeof data.email === "string" ? data.email : undefined);
        if (resolved && resolved !== ownerUid) {
            uidSet.add(resolved);
        }
    }));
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
async function dispatchPushToUser(input) {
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
    const baseRecord = {
        title,
        body,
        category: input.category,
        severity: input.severity,
        status: "QUEUED",
        read: false,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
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
    const dataPayload = {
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
    const message = {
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
        const response = await (0, messaging_1.getMessaging)().sendEachForMulticast(message);
        let prunedTokenCount = 0;
        const failureReasons = [];
        const deletePromises = [];
        response.responses.forEach((res, idx) => {
            if (!res.success && res.error) {
                const code = res.error.code || "unknown_error";
                if (INVALID_TOKEN_CODES.has(code)) {
                    prunedTokenCount += 1;
                    deletePromises.push(tokenDocs[idx].ref.delete());
                }
                else {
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
        const summaryReason = sanitizePlainText(failureReasons.length > 0
            ? `FCM provider rejected dispatch: ${Array.from(new Set(failureReasons)).join(", ")}`
            : "All registered device tokens were expired and removed.", 240);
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
    }
    catch (err) {
        logger.error("FCM multicast dispatch error", {
            recipientUid: input.recipientUid,
            category: input.category,
            error: err instanceof Error ? err.message : String(err),
        });
        await notifRef.update({
            status: "FAILED",
            failureReason: sanitizePlainText(err instanceof Error ? err.message : "FCM dispatch failed.", 240),
        });
        return {
            status: "FAILED",
            sentCount: 0,
            failedCount: tokens.length,
            prunedTokenCount: 0,
        };
    }
}
//# sourceMappingURL=fcmDispatcher.js.map