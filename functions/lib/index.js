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
exports.expireStaleLocationShares = exports.onEmergencyRelayLogCreated = exports.onLocationShareWritten = exports.onAssistanceRequestUpdated = exports.onAssistanceRequestCreated = exports.onEmergencyEventUpdated = exports.onEmergencyEventCreated = void 0;
const firestore_1 = require("firebase-functions/v2/firestore");
const scheduler_1 = require("firebase-functions/v2/scheduler");
const firestore_2 = require("firebase-admin/firestore");
const logger = __importStar(require("firebase-functions/logger"));
const fcmDispatcher_1 = require("./fcmDispatcher");
function formatLocationSummary(location) {
    if (!location)
        return "Location unavailable";
    const label = typeof location.label === "string" ? location.label.trim() : "";
    const available = location.available === true;
    const lat = typeof location.latitude === "number" ? location.latitude : null;
    const lng = typeof location.longitude === "number" ? location.longitude : null;
    if (available && lat !== null && lng !== null) {
        const coordStr = `${lat.toFixed(5)}, ${lng.toFixed(5)}`;
        return label ? `${label} (${coordStr})` : coordStr;
    }
    return label || "GPS fix unavailable";
}
/**
 * 1. SOS / Duress Emergency Created -> fan out high-priority push to all linked SafeHer guardians.
 */
exports.onEmergencyEventCreated = (0, firestore_1.onDocumentCreated)({
    document: "emergency_events/{incidentId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const snap = event.data;
    if (!snap)
        return;
    const data = snap.data();
    const incidentId = event.params.incidentId;
    const ownerUid = typeof data.userId === "string" ? data.userId : "";
    if (!ownerUid)
        return;
    const emergencyType = data.emergencyType === "DURESS" ? "DURESS" : "NORMAL";
    const locationText = formatLocationSummary(data.location);
    const db = (0, fcmDispatcher_1.getSafeHerDb)();
    const ownerSnap = await db.collection("users").doc(ownerUid).get();
    const ownerName = typeof ownerSnap.get("fullName") === "string" && ownerSnap.get("fullName").trim()
        ? ownerSnap.get("fullName").trim()
        : "A SafeHer contact";
    const guardianUids = await (0, fcmDispatcher_1.resolveLinkedGuardianUids)(ownerUid);
    if (guardianUids.length === 0) {
        logger.info("No linked SafeHer guardian accounts for SOS fan-out", { incidentId });
        return;
    }
    const title = emergencyType === "DURESS"
        ? `SILENT DURESS ALERT: ${ownerName}`
        : `EMERGENCY SOS: ${ownerName}`;
    const body = emergencyType === "DURESS"
        ? `${ownerName} entered a silent duress code. Last known location: ${locationText}.`
        : `${ownerName} triggered an SOS alert. Location: ${locationText}.`;
    await Promise.allSettled(guardianUids.map((recipientUid) => (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid,
        notificationId: `sos_${incidentId}_created`,
        title,
        body,
        category: "SOS",
        severity: "CRITICAL",
        route: "sos",
        incidentId,
    })));
});
/**
 * 2. SOS / Duress Emergency Updated -> notify linked guardians when resolved or cancelled.
 */
exports.onEmergencyEventUpdated = (0, firestore_1.onDocumentUpdated)({
    document: "emergency_events/{incidentId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after)
        return;
    const prevStatus = before.status;
    const nextStatus = after.status;
    if (prevStatus === nextStatus)
        return;
    if (nextStatus !== "RESOLVED" && nextStatus !== "CANCELLED")
        return;
    const incidentId = event.params.incidentId;
    const ownerUid = typeof after.userId === "string" ? after.userId : "";
    if (!ownerUid)
        return;
    const db = (0, fcmDispatcher_1.getSafeHerDb)();
    const ownerSnap = await db.collection("users").doc(ownerUid).get();
    const ownerName = typeof ownerSnap.get("fullName") === "string" && ownerSnap.get("fullName").trim()
        ? ownerSnap.get("fullName").trim()
        : "Your SafeHer contact";
    const guardianUids = await (0, fcmDispatcher_1.resolveLinkedGuardianUids)(ownerUid);
    if (guardianUids.length === 0)
        return;
    const statusWord = nextStatus === "RESOLVED" ? "resolved" : "cancelled";
    await Promise.allSettled(guardianUids.map((recipientUid) => (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid,
        notificationId: `sos_${incidentId}_${nextStatus.toLowerCase()}`,
        title: `SOS Update: ${ownerName}`,
        body: `${ownerName} marked emergency incident ${incidentId} as ${statusWord}.`,
        category: "SOS",
        severity: "MEDIUM",
        route: "sos",
        incidentId,
    })));
});
/**
 * 3. Community Assistance Request Created -> push notification to selected opted-in volunteer.
 */
exports.onAssistanceRequestCreated = (0, firestore_1.onDocumentCreated)({
    document: "assistance_requests/{requestId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const snap = event.data;
    if (!snap)
        return;
    const data = snap.data();
    const requestId = event.params.requestId;
    const volunteerUid = typeof data.volunteerUid === "string" ? data.volunteerUid : "";
    const requesterName = typeof data.requesterName === "string" && data.requesterName.trim()
        ? data.requesterName.trim()
        : "A SafeHer member";
    const locationLabel = typeof data.locationLabel === "string" ? data.locationLabel.trim() : "nearby";
    const message = typeof data.message === "string" ? data.message.trim() : "";
    if (!volunteerUid)
        return;
    await (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid: volunteerUid,
        notificationId: `assist_${requestId}_created`,
        title: `Assistance Request from ${requesterName}`,
        body: `${message} (${locationLabel})`.trim(),
        category: "ASSISTANCE_REQUEST",
        severity: "HIGH",
        route: "community",
        requestId,
    });
});
/**
 * 4. Community Assistance Request Status Updated -> notify requester on ACCEPTED / DECLINED / RESOLVED.
 */
exports.onAssistanceRequestUpdated = (0, firestore_1.onDocumentUpdated)({
    document: "assistance_requests/{requestId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after)
        return;
    const prevStatus = before.status;
    const nextStatus = after.status;
    if (prevStatus === nextStatus)
        return;
    const requestId = event.params.requestId;
    const requesterUid = typeof after.requesterUid === "string" ? after.requesterUid : "";
    const volunteerName = typeof after.volunteerName === "string" && after.volunteerName.trim()
        ? after.volunteerName.trim()
        : "Your community volunteer";
    if (!requesterUid)
        return;
    if (nextStatus !== "ACCEPTED" && nextStatus !== "DECLINED" && nextStatus !== "RESOLVED") {
        return;
    }
    const verb = nextStatus === "ACCEPTED"
        ? "accepted your assistance request"
        : nextStatus === "DECLINED"
            ? "declined your assistance request"
            : "marked your assistance request resolved";
    await (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid: requesterUid,
        notificationId: `assist_${requestId}_${String(nextStatus).toLowerCase()}`,
        title: `Assistance Request ${nextStatus}`,
        body: `${volunteerName} ${verb}.`,
        category: "ASSISTANCE_REQUEST",
        severity: nextStatus === "ACCEPTED" ? "HIGH" : "MEDIUM",
        route: "community",
        requestId,
    });
});
/**
 * 5. Live Location Share Started/Updated -> notify newly authorized SafeHer recipients.
 */
exports.onLocationShareWritten = (0, firestore_1.onDocumentWritten)({
    document: "location_shares/{shareId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const after = event.data?.after.data();
    if (!after || after.active !== true)
        return;
    const before = event.data?.before.data();
    const ownerUid = typeof after.ownerUid === "string" ? after.ownerUid : event.params.shareId;
    const ownerName = typeof after.ownerName === "string" && after.ownerName.trim()
        ? after.ownerName.trim()
        : "A SafeHer contact";
    const locationLabel = typeof after.locationLabel === "string" ? after.locationLabel.trim() : "live location";
    const expiresAtMs = typeof after.expiresAtMs === "number" ? after.expiresAtMs : 0;
    if (expiresAtMs <= Date.now())
        return;
    const beforeActive = before?.active === true;
    const prevUids = new Set(beforeActive && Array.isArray(before?.sharedWithUids) ? before.sharedWithUids : []);
    const prevEmails = new Set(beforeActive && Array.isArray(before?.sharedWithEmails)
        ? before.sharedWithEmails.map((e) => String(e).toLowerCase())
        : []);
    const nextUids = Array.isArray(after.sharedWithUids) ? after.sharedWithUids : [];
    const nextEmails = Array.isArray(after.sharedWithEmails)
        ? after.sharedWithEmails.map((e) => String(e).toLowerCase())
        : [];
    const newlyAddedUids = new Set();
    nextUids.forEach((u) => {
        if (typeof u === "string" && u && u !== ownerUid && !prevUids.has(u)) {
            newlyAddedUids.add(u);
        }
    });
    await Promise.all(nextEmails
        .filter((email) => !prevEmails.has(email))
        .map(async (email) => {
        const uid = await (0, fcmDispatcher_1.resolveRecipientUid)(undefined, email);
        if (uid && uid !== ownerUid) {
            newlyAddedUids.add(uid);
        }
    }));
    if (newlyAddedUids.size === 0)
        return;
    const shareWindowKey = String(Math.floor(expiresAtMs / 60000));
    await Promise.allSettled(Array.from(newlyAddedUids).map((recipientUid) => (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid,
        notificationId: `share_${ownerUid}_${shareWindowKey}`,
        title: `${ownerName} shared live location`,
        body: `Live GPS tracking active near ${locationLabel}. Tap to open the live map.`,
        category: "LOCATION_SHARE",
        severity: "MEDIUM",
        route: "map",
    })));
});
/**
 * 6. BLE Emergency Relay Log Created -> correlate `incidentId` / `incidentToken` with `emergency_events`
 *    and notify victim's linked guardians if an active offline SOS was relayed to the cloud.
 */
exports.onEmergencyRelayLogCreated = (0, firestore_1.onDocumentCreated)({
    document: "emergency_relay_logs/{relayLogId}",
    database: fcmDispatcher_1.SAFEHER_DATABASE_ID,
}, async (event) => {
    const snap = event.data;
    if (!snap)
        return;
    const data = snap.data();
    const incidentKey = typeof data.incidentId === "string" ? data.incidentId.trim() : "";
    if (!incidentKey)
        return;
    const db = (0, fcmDispatcher_1.getSafeHerDb)();
    let eventDoc = await db.collection("emergency_events").doc(incidentKey).get();
    if (!eventDoc.exists) {
        const byToken = await db
            .collection("emergency_events")
            .where("incidentToken", "==", incidentKey)
            .where("status", "==", "ACTIVE")
            .limit(1)
            .get();
        if (!byToken.empty) {
            eventDoc = byToken.docs[0];
        }
    }
    if (!eventDoc.exists) {
        logger.info("Relay log received with no matching emergency_events document yet", {
            relayLogId: event.params.relayLogId,
        });
        return;
    }
    const eventData = eventDoc.data();
    if (!eventData || eventData.status !== "ACTIVE")
        return;
    await eventDoc.ref.update({
        relayStatus: "RELAYED",
        updatedAt: firestore_2.FieldValue.serverTimestamp(),
    });
    const ownerUid = typeof eventData.userId === "string" ? eventData.userId : "";
    if (!ownerUid)
        return;
    const guardianUids = await (0, fcmDispatcher_1.resolveLinkedGuardianUids)(ownerUid);
    if (guardianUids.length === 0)
        return;
    const locationText = formatLocationSummary(eventData.location);
    await Promise.allSettled(guardianUids.map((recipientUid) => (0, fcmDispatcher_1.dispatchPushToUser)({
        recipientUid,
        notificationId: `relay_${eventDoc.id}_${event.params.relayLogId}`,
        title: "Offline SOS Relayed via Nearby Device",
        body: `An active SafeHer SOS beacon was relayed to the cloud. Last location: ${locationText}.`,
        category: "SOS",
        severity: "CRITICAL",
        route: "sos",
        incidentId: eventDoc.id,
    })));
});
/**
 * 7. Scheduled Cleanup: Deactivate expired `location_shares` every 15 minutes.
 */
exports.expireStaleLocationShares = (0, scheduler_1.onSchedule)({
    schedule: "every 15 minutes",
    timeZone: "Etc/UTC",
}, async () => {
    const db = (0, fcmDispatcher_1.getSafeHerDb)();
    const nowMs = Date.now();
    const expiredSnap = await db
        .collection("location_shares")
        .where("active", "==", true)
        .where("expiresAtMs", "<=", nowMs)
        .limit(200)
        .get();
    if (expiredSnap.empty)
        return;
    const batch = db.batch();
    expiredSnap.docs.forEach((doc) => {
        batch.update(doc.ref, {
            active: false,
            updatedAt: firestore_2.FieldValue.serverTimestamp(),
        });
    });
    await batch.commit();
    logger.info("Deactivated expired live location shares", {
        count: expiredSnap.size,
    });
});
//# sourceMappingURL=index.js.map