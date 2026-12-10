import {
  onDocumentCreated,
  onDocumentUpdated,
  onDocumentWritten,
} from "firebase-functions/v2/firestore";
import { onSchedule } from "firebase-functions/v2/scheduler";
import { onRequest } from "firebase-functions/v2/https";
import { getAuth } from "firebase-admin/auth";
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
    const mapLink = `https://maps.google.com/?q=${lat.toFixed(5)},${lng.toFixed(5)}`;
    return label ? `${label} (${coordStr}) ${mapLink}` : `${coordStr} ${mapLink}`;
  }
  return label || "GPS fix unavailable";
}

/**
 * 1. SOS / Duress Emergency Created -> resolve authorized guardians, record lifecycle status,
 *    and fan out high-priority push notifications with real map links when coordinates exist.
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
    const existingRecipients: string[] = Array.isArray(data.authorizedRecipientUids)
      ? data.authorizedRecipientUids.filter((u: unknown): u is string => typeof u === "string")
      : [];
    const mergedRecipients = Array.from(new Set([...existingRecipients, ...guardianUids])).slice(0, 10);

    await snap.ref.update({
      authorizedRecipientUids: mergedRecipients,
      lifecycleStatus: "PROCESSING",
      updatedAt: FieldValue.serverTimestamp(),
    });

    if (mergedRecipients.length === 0) {
      logger.info("No linked SafeHer guardian accounts for SOS fan-out", { incidentId });
      await snap.ref.update({
        lifecycleStatus: "FAILED",
        updatedAt: FieldValue.serverTimestamp(),
      });
      return;
    }

    const title =
      emergencyType === "DURESS"
        ? `SILENT DURESS ALERT: ${ownerName}`
        : `EMERGENCY SOS: ${ownerName}`;
    const body =
      emergencyType === "DURESS"
        ? `${ownerName} entered a silent duress code. Last known location: ${locationText}`
        : `${ownerName} triggered an SOS alert. Location: ${locationText}`;

    const results = await Promise.allSettled(
      mergedRecipients.map((recipientUid) =>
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

    const anyDispatched = results.some(
      (r) => r.status === "fulfilled" && r.value.status === "SENT_TO_PROVIDER"
    );
    await snap.ref.update({
      lifecycleStatus: anyDispatched ? "NOTIFICATION_SENT" : "FAILED",
      updatedAt: FieldValue.serverTimestamp(),
    });
  }
);

/**
 * 1b. Emergency Recipient Acknowledgment Created -> update incident lifecycleStatus to
 *     ACKNOWLEDGED / RESPONDING (if active) and notify the SOS owner in real time.
 */
export const onEmergencyAcknowledgmentCreated = onDocumentWritten(
  {
    document: "emergency_events/{incidentId}/acknowledgments/{responderUid}",
    database: SAFEHER_DATABASE_ID,
  },
  async (event) => {
    const after = event.data?.after.data();
    if (!after) return;

    const incidentId = event.params.incidentId;
    const responderUid = event.params.responderUid;
    const responderName =
      typeof after.responderName === "string" && after.responderName.trim()
        ? after.responderName.trim()
        : "Trusted contact";
    const responseStatus = after.responseStatus === "RESPONDING" ? "RESPONDING" : "ACKNOWLEDGED";

    const db = getSafeHerDb();
    const incidentRef = db.collection("emergency_events").doc(incidentId);
    const incidentSnap = await incidentRef.get();
    if (!incidentSnap.exists) return;

    const incidentData = incidentSnap.data();
    if (!incidentData || incidentData.status !== "ACTIVE") return;

    const ownerUid = typeof incidentData.userId === "string" ? incidentData.userId : "";
    if (!ownerUid || ownerUid === responderUid) return;

    const authorizedRecipients = Array.isArray(incidentData.authorizedRecipientUids)
      ? incidentData.authorizedRecipientUids.filter((u: unknown): u is string => typeof u === "string")
      : [];
    if (!authorizedRecipients.includes(responderUid)) {
      logger.warn("Blocked unauthorized acknowledgment trigger", { incidentId });
      return;
    }

    await incidentRef.update({
      lifecycleStatus: responseStatus,
      updatedAt: FieldValue.serverTimestamp(),
    });

    await dispatchPushToUser({
      recipientUid: ownerUid,
      notificationId: `ack_${incidentId}_${responderUid}_${responseStatus.toLowerCase()}`,
      title:
        responseStatus === "RESPONDING"
          ? `${responderName} is responding to your SOS`
          : `${responderName} acknowledged your SOS`,
      body:
        typeof after.note === "string" && after.note.trim()
          ? `${responderName}: ${after.note.trim()}`
          : `${responderName} confirmed receipt of emergency incident ${incidentId}.`,
      category: "SOS",
      severity: "HIGH",
      route: "sos",
      incidentId,
    });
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
 * 7. Scheduled Cleanup: Deactivate expired `location_shares` and expire stale `PENDING`
 *    `assistance_requests` every 15 minutes.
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

    if (!expiredSnap.empty) {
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

    const expiredAssistSnap = await db
      .collection("assistance_requests")
      .where("status", "==", "PENDING")
      .where("expiresAtMs", "<=", nowMs)
      .limit(200)
      .get();

    if (!expiredAssistSnap.empty) {
      const assistBatch = db.batch();
      expiredAssistSnap.docs.forEach((doc) => {
        const exp = doc.get("expiresAtMs");
        if (typeof exp === "number" && exp > 0) {
          assistBatch.update(doc.ref, {
            status: "CANCELLED",
            updatedAt: FieldValue.serverTimestamp(),
          });
        }
      });
      await assistBatch.commit();
      logger.info("Cancelled expired pending assistance requests", {
        count: expiredAssistSnap.size,
      });
    }
  }
);

/**
 * 8. Security Lockout Notification Endpoint: receives lockout alert events for an email
 *    without ever revealing whether the account exists (always returns 202 `{ ok: true }`),
 *    notifies registered user devices via FCM, and forwards to a server-configured transactional
 *    email webhook (`LOCKOUT_EMAIL_WEBHOOK_URL`) when set.
 */
export const reportLoginLockoutAlert = onRequest(
  { maxInstances: 10 },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ ok: false });
      return;
    }

    const rawEmail =
      typeof req.body?.email === "string" ? req.body.email.trim().toLowerCase() : "";
    const emailPattern = /^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\.[A-Za-z]{2,24}$/;
    if (!emailPattern.test(rawEmail)) {
      res.status(202).json({ ok: true });
      return;
    }

    try {
      const userRecord = await getAuth().getUserByEmail(rawEmail);
      const alertWindowBucket = Math.floor(Date.now() / (15 * 60 * 1000));
      await dispatchPushToUser({
        recipientUid: userRecord.uid,
        notificationId: `lockout_${alertWindowBucket}`,
        title: "Security Alert: Sign-In Temporarily Locked",
        body: "Repeated failed sign-in attempts triggered a 15-minute account protection lockout. If this wasn't you, reset your password.",
        category: "SYSTEM",
        severity: "CRITICAL",
        route: "profile",
      });

      const emailWebhook = process.env.LOCKOUT_EMAIL_WEBHOOK_URL?.trim();
      if (emailWebhook && emailWebhook.startsWith("https://")) {
        await fetch(emailWebhook, {
          method: "POST",
          headers: {
            "Content-Type": "application/json",
            ...(process.env.LOCKOUT_EMAIL_WEBHOOK_TOKEN
              ? { Authorization: `Bearer ${process.env.LOCKOUT_EMAIL_WEBHOOK_TOKEN}` }
              : {}),
          },
          body: JSON.stringify({
            to: rawEmail,
            subject: "SafeHer Security Alert: Temporary Sign-In Lockout",
            event: "AUTH_ACCOUNT_LOCKED_15M",
            occurredAtIso: new Date().toISOString(),
          }),
        }).catch((err) => {
          logger.warn("Lockout email webhook dispatch failed", {
            error: err instanceof Error ? err.name : "WebhookError",
          });
        });
      }
    } catch {
      // Uniform 202 response prevents email enumeration even if lookup misses.
    }

    res.status(202).json({ ok: true });
  }
);
