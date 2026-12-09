import {
  onDocumentCreated,
  onDocumentUpdated,
  onDocumentWritten,
} from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { FieldValue } from "firebase-admin/firestore";
import * as logger from "firebase-functions/logger";
import {
  SAFEHER_DATABASE_ID,
  dispatchPushToUser,
  getSafeHerDb,
  resolveLinkedGuardianUids,
  resolveRecipientUid,
} from "./fcmDispatcher";

function formatLocationSummary(location: Record<string, unknown> | undefined): string {
  if (!location) return "Location unavailable";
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
export const onEmergencyEventCreated = onDocumentCreated(
  {
    document: "emergency_events/{incidentId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data();
    const incidentId = event.params.incidentId;
    const ownerUid = typeof data.userId === "string" ? data.userId : "";
    if (!ownerUid) return;

    const emergencyType = data.emergencyType === "DURESS" ? "DURESS" : "NORMAL";
    const locationText = formatLocationSummary(
      data.location as Record<string, unknown> | undefined
    );

    const db = getSafeHerDb();
    const ownerSnap = await db.collection("users").doc(ownerUid).get();
    const ownerName =
      typeof ownerSnap.get("fullName") === "string" && ownerSnap.get("fullName").trim()
        ? ownerSnap.get("fullName").trim()
        : "A SafeHer contact";

    const guardianUids = await resolveLinkedGuardianUids(ownerUid);
    if (guardianUids.length === 0) {
      logger.info("No linked SafeHer guardian accounts for SOS fan-out", { incidentId });
      return;
    }

    const title =
      emergencyType === "DURESS"
        ? `SILENT DURESS ALERT: ${ownerName}`
        : `EMERGENCY SOS: ${ownerName}`;
    const body =
      emergencyType === "DURESS"
        ? `${ownerName} entered a silent duress code. Last known location: ${locationText}.`
        : `${ownerName} triggered an SOS alert. Location: ${locationText}.`;

    await Promise.allSettled(
      guardianUids.map((recipientUid) =>
        dispatchPushToUser({
          recipientUid,
          notificationId: `sos_${incidentId}_created`,
          title,
          body,
          category: "SOS",
          severity: "CRITICAL",
          route: "sos",
          incidentId,
        })
      )
    );
  }
);

/**
 * 2. SOS / Duress Emergency Updated -> notify linked guardians when resolved or cancelled.
 */
export const onEmergencyEventUpdated = onDocumentUpdated(
  {
    document: "emergency_events/{incidentId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const prevStatus = before.status;
    const nextStatus = after.status;
    if (prevStatus === nextStatus) return;
    if (nextStatus !== "RESOLVED" && nextStatus !== "CANCELLED") return;

    const incidentId = event.params.incidentId;
    const ownerUid = typeof after.userId === "string" ? after.userId : "";
    if (!ownerUid) return;

    const db = getSafeHerDb();
    const ownerSnap = await db.collection("users").doc(ownerUid).get();
    const ownerName =
      typeof ownerSnap.get("fullName") === "string" && ownerSnap.get("fullName").trim()
        ? ownerSnap.get("fullName").trim()
        : "Your SafeHer contact";

    const guardianUids = await resolveLinkedGuardianUids(ownerUid);
    if (guardianUids.length === 0) return;

    const statusWord = nextStatus === "RESOLVED" ? "resolved" : "cancelled";
    await Promise.allSettled(
      guardianUids.map((recipientUid) =>
        dispatchPushToUser({
          recipientUid,
          notificationId: `sos_${incidentId}_${nextStatus.toLowerCase()}`,
          title: `SOS Update: ${ownerName}`,
          body: `${ownerName} marked emergency incident ${incidentId} as ${statusWord}.`,
          category: "SOS",
          severity: "MEDIUM",
          route: "sos",
          incidentId,
        })
      )
    );
  }
);

/**
 * 3. Community Assistance Request Created -> push notification to selected opted-in volunteer.
 */
export const onAssistanceRequestCreated = onDocumentCreated(
  {
    document: "assistance_requests/{requestId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data();
    const requestId = event.params.requestId;
    const volunteerUid = typeof data.volunteerUid === "string" ? data.volunteerUid : "";
    const requesterName =
      typeof data.requesterName === "string" && data.requesterName.trim()
        ? data.requesterName.trim()
        : "A SafeHer member";
    const locationLabel =
      typeof data.locationLabel === "string" ? data.locationLabel.trim() : "nearby";
    const message = typeof data.message === "string" ? data.message.trim() : "";

    if (!volunteerUid) return;

    await dispatchPushToUser({
      recipientUid: volunteerUid,
      notificationId: `assist_${requestId}_created`,
      title: `Assistance Request from ${requesterName}`,
      body: `${message} (${locationLabel})`.trim(),
      category: "ASSISTANCE_REQUEST",
      severity: "HIGH",
      route: "community",
      requestId,
    });
  }
);

/**
 * 4. Community Assistance Request Status Updated -> notify requester on ACCEPTED / DECLINED / RESOLVED.
 */
export const onAssistanceRequestUpdated = onDocumentUpdated(
  {
    document: "assistance_requests/{requestId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const before = event.data?.before.data();
    const after = event.data?.after.data();
    if (!before || !after) return;

    const prevStatus = before.status;
    const nextStatus = after.status;
    if (prevStatus === nextStatus) return;

    const requestId = event.params.requestId;
    const requesterUid = typeof after.requesterUid === "string" ? after.requesterUid : "";
    const volunteerName =
      typeof after.volunteerName === "string" && after.volunteerName.trim()
        ? after.volunteerName.trim()
        : "Your community volunteer";

    if (!requesterUid) return;
    if (nextStatus !== "ACCEPTED" && nextStatus !== "DECLINED" && nextStatus !== "RESOLVED") {
      return;
    }

    const verb =
      nextStatus === "ACCEPTED"
        ? "accepted your assistance request"
        : nextStatus === "DECLINED"
        ? "declined your assistance request"
        : "marked your assistance request resolved";

    await dispatchPushToUser({
      recipientUid: requesterUid,
      notificationId: `assist_${requestId}_${String(nextStatus).toLowerCase()}`,
      title: `Assistance Request ${nextStatus}`,
      body: `${volunteerName} ${verb}.`,
      category: "ASSISTANCE_REQUEST",
      severity: nextStatus === "ACCEPTED" ? "HIGH" : "MEDIUM",
      route: "community",
      requestId,
    });
  }
);

/**
 * 5. Live Location Share Started/Updated -> notify newly authorized SafeHer recipients.
 */
export const onLocationShareWritten = onDocumentWritten(
  {
    document: "location_shares/{shareId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const after = event.data?.after.data();
    if (!after || after.active !== true) return;

    const before = event.data?.before.data();
    const ownerUid = typeof after.ownerUid === "string" ? after.ownerUid : event.params.shareId;
    const ownerName =
      typeof after.ownerName === "string" && after.ownerName.trim()
        ? after.ownerName.trim()
        : "A SafeHer contact";
    const locationLabel =
      typeof after.locationLabel === "string" ? after.locationLabel.trim() : "live location";
    const expiresAtMs = typeof after.expiresAtMs === "number" ? after.expiresAtMs : 0;
    if (expiresAtMs <= Date.now()) return;

    const beforeActive = before?.active === true;
    const prevUids = new Set<string>(
      beforeActive && Array.isArray(before?.sharedWithUids) ? before.sharedWithUids : []
    );
    const prevEmails = new Set<string>(
      beforeActive && Array.isArray(before?.sharedWithEmails)
        ? before.sharedWithEmails.map((e: unknown) => String(e).toLowerCase())
        : []
    );

    const nextUids: string[] = Array.isArray(after.sharedWithUids) ? after.sharedWithUids : [];
    const nextEmails: string[] = Array.isArray(after.sharedWithEmails)
      ? after.sharedWithEmails.map((e: unknown) => String(e).toLowerCase())
      : [];

    const newlyAddedUids = new Set<string>();
    nextUids.forEach((u) => {
      if (typeof u === "string" && u && u !== ownerUid && !prevUids.has(u)) {
        newlyAddedUids.add(u);
      }
    });

    await Promise.all(
      nextEmails
        .filter((email) => !prevEmails.has(email))
        .map(async (email) => {
          const uid = await resolveRecipientUid(undefined, email);
          if (uid && uid !== ownerUid) {
            newlyAddedUids.add(uid);
          }
        })
    );

    if (newlyAddedUids.size === 0) return;

    const shareWindowKey = String(Math.floor(expiresAtMs / 60000));
    await Promise.allSettled(
      Array.from(newlyAddedUids).map((recipientUid) =>
        dispatchPushToUser({
          recipientUid,
          notificationId: `share_${ownerUid}_${shareWindowKey}`,
          title: `${ownerName} shared live location`,
          body: `Live GPS tracking active near ${locationLabel}. Tap to open the live map.`,
          category: "LOCATION_SHARE",
          severity: "MEDIUM",
          route: "map",
        })
      )
    );
  }
);

/**
 * 6. BLE Emergency Relay Log Created -> correlate `incidentId` / `incidentToken` with `emergency_events`
 *    and notify victim's linked guardians if an active offline SOS was relayed to the cloud.
 */
export const onEmergencyRelayLogCreated = onDocumentCreated(
  {
    document: "emergency_relay_logs/{relayLogId}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const snap = event.data;
    if (!snap) return;

    const data = snap.data();
    const incidentKey = typeof data.incidentId === "string" ? data.incidentId.trim() : "";
    if (!incidentKey) return;

    const db = getSafeHerDb();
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
    if (!eventData || eventData.status !== "ACTIVE") return;

    await eventDoc.ref.update({
      relayStatus: "RELAYED",
      updatedAt: FieldValue.serverTimestamp(),
    });

    const ownerUid = typeof eventData.userId === "string" ? eventData.userId : "";
    if (!ownerUid) return;

    const guardianUids = await resolveLinkedGuardianUids(ownerUid);
    if (guardianUids.length === 0) return;

    const locationText = formatLocationSummary(
      eventData.location as Record<string, unknown> | undefined
    );

    await Promise.allSettled(
      guardianUids.map((recipientUid) =>
        dispatchPushToUser({
          recipientUid,
          notificationId: `relay_${eventDoc.id}_${event.params.relayLogId}`,
          title: "Offline SOS Relayed via Nearby Device",
          body: `An active SafeHer SOS beacon was relayed to the cloud. Last location: ${locationText}.`,
          category: "SOS",
          severity: "CRITICAL",
          route: "sos",
          incidentId: eventDoc.id,
        })
      )
    );
  }
);

/**
 * 7. Scheduled Cleanup: Deactivate expired `location_shares` every 15 minutes.
 */
export const expireStaleLocationShares = onSchedule(
  {
    schedule: "every 15 minutes",
    timeZone: "Etc/UTC",
  },
  async () => {
    const db = getSafeHerDb();
    const nowMs = Date.now();
    const expiredSnap = await db
      .collection("location_shares")
      .where("active", "==", true)
      .where("expiresAtMs", "<=", nowMs)
      .limit(200)
      .get();

    if (expiredSnap.empty) return;

    const batch = db.batch();
    expiredSnap.docs.forEach((doc) => {
      batch.update(doc.ref, {
        active: false,
        updatedAt: FieldValue.serverTimestamp(),
      });
    });
    await batch.commit();
    logger.info("Deactivated expired live location shares", {
      count: expiredSnap.size,
    });
  }
);
