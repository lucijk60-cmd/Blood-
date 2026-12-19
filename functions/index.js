/**
 * Firebase Cloud Functions v1
 * Blood Donor Alert - 30km Radius Filtering
 */

// Firebase Functions SDK v2 package, using its maintained v1 compatibility namespace
// so existing 1st-gen triggers and billing stay unchanged.
const functions = require("firebase-functions/v1");
const admin = require("firebase-admin");
const { getFirestore } = require("firebase-admin/firestore");

admin.initializeApp();

const DATABASE_ID = process.env.FIRESTORE_DATABASE_ID || "ai-studio-android-bdc436d8-3a14-4c03-9d46-a9bf23046815";
let db;
try {
  db = getFirestore(DATABASE_ID);
} catch (err) {
  console.warn("Could not bind named database, falling back to default:", err.message);
  db = admin.firestore();
}

const ALERT_RADIUS_KM = 30.0;
const EARTH_RADIUS_KM = 6371.0;

const VALID_GROUPS = [
  "A+", "A-", "B+", "B-",
  "AB+", "AB-", "O+", "O-"
];

/**
 * Convert number or numeric string to a finite number.
 */
function toNumber(value) {
  if (typeof value === "number") {
    return Number.isFinite(value) ? value : null;
  }

  if (typeof value === "string" && value.trim() !== "") {
    const n = Number(value.trim());
    return Number.isFinite(n) ? n : null;
  }

  return null;
}

/**
 * Validate GPS coordinates.
 */
function isValidCoordinate(lat, lon) {
  if (typeof lat !== "number" || typeof lon !== "number") {
    return false;
  }

  if (!Number.isFinite(lat) || !Number.isFinite(lon)) {
    return false;
  }

  if (lat === 0 && lon === 0) {
    return false;
  }

  return (
    lat >= -90 &&
    lat <= 90 &&
    lon >= -180 &&
    lon <= 180
  );
}

/**
 * Extract coordinates from Firestore document.
 */
function extractCoordinates(data) {
  if (!data) return null;

  let lat = toNumber(data.latitude);
  let lon = toNumber(data.longitude);

  if (
    (lat === null || lon === null) &&
    data.location
  ) {
    const location = data.location;

    const gLat = toNumber(
      location.latitude ?? location._latitude
    );

    const gLon = toNumber(
      location.longitude ?? location._longitude
    );

    if (gLat !== null && gLon !== null) {
      lat = gLat;
      lon = gLon;
    }
  }

  if (!isValidCoordinate(lat, lon)) {
    return null;
  }

  return { lat, lon };
}

/**
 * Calculate distance using the Haversine formula.
 */
function calculateDistanceKm(lat1, lon1, lat2, lon2) {
  const toRadians = Math.PI / 180;

  const dLat = (lat2 - lat1) * toRadians;
  const dLon = (lon2 - lon1) * toRadians;

  const rLat1 = lat1 * toRadians;
  const rLat2 = lat2 * toRadians;

  const a =
    Math.sin(dLat / 2) ** 2 +
    Math.cos(rLat1) *
      Math.cos(rLat2) *
      Math.sin(dLon / 2) ** 2;

  const safeA = Math.max(0, Math.min(1, a));

  return (
    EARTH_RADIUS_KM *
    2 *
    Math.atan2(
      Math.sqrt(safeA),
      Math.sqrt(1 - safeA)
    )
  );
}

/**
 * Normalize blood group.
 */
function normalizeBloodGroup(value) {
  if (typeof value !== "string") return null;

  const group = value
    .trim()
    .toUpperCase()
    .replace(/\s+/g, "");

  return VALID_GROUPS.includes(group)
    ? group
    : null;
}

/**
 * Red-cell donor compatibility:
 * donor -> patient.
 */
function isBloodCompatible(donorGroup, patientGroup) {
  const donor = normalizeBloodGroup(donorGroup);
  const patient = normalizeBloodGroup(patientGroup);

  if (!donor || !patient) return false;

  const compatibleRecipients = {
    "O-": ["O-", "O+", "A-", "A+", "B-", "B+", "AB-", "AB+"],
    "O+": ["O+", "A+", "B+", "AB+"],
    "A-": ["A-", "A+", "AB-", "AB+"],
    "A+": ["A+", "AB+"],
    "B-": ["B-", "B+", "AB-", "AB+"],
    "B+": ["B+", "AB+"],
    "AB-": ["AB-", "AB+"],
    "AB+": ["AB+"]
  };

  return compatibleRecipients[donor].includes(patient);
}

/**
 * Remove invalid tokens belonging to users.
 */
async function pruneInvalidTokens(userIds) {
  const uniqueIds = [...new Set(userIds)];

  for (let i = 0; i < uniqueIds.length; i += 400) {
    const batch = db.batch();

    uniqueIds.slice(i, i + 400).forEach((userId) => {
      batch.update(db.collection("users").doc(userId), {
        fcmToken: admin.firestore.FieldValue.delete()
      });
    });

    await batch.commit();
  }
}

/** Remove invalid device-token documents after FCM rejects them. */
async function pruneInvalidDeviceTokens(deviceRefs) {
  const uniqueRefs = [...new Set(deviceRefs)];
  for (let i = 0; i < uniqueRefs.length; i += 400) {
    const batch = db.batch();
    uniqueRefs.slice(i, i + 400).forEach((path) => batch.delete(db.doc(path)));
    await batch.commit();
  }
}

/**
 * V1 Firestore trigger:
 * Triggered when requests/{requestId} is created.
 */
exports.onEmergencyBloodRequestCreated =
  functions
    .runWith({ failurePolicy: true })
    .region("europe-west1")
    .firestore
    .database(DATABASE_ID)
    .document("requests/{requestId}")
    .onCreate(async (snapshot, context) => {
      const request = snapshot.data();
      const requestId = context.params.requestId;

      if (!request) {
        console.log("Request document has no data.");
        return null;
      }

      const status = String(request.status || "")
        .trim()
        .toUpperCase();

      if (status !== "ACTIVE") {
        console.log(
          `Request ${requestId} is not ACTIVE.`
        );
        return null;
      }

      // A valid patient blood group is mandatory.
      const patientGroup = normalizeBloodGroup(
        request.bloodGroup
      );

      if (!patientGroup) {
        console.error(
          `Invalid blood group for request ${requestId}.`
        );
        return null;
      }

      // Patient location must be valid.
      const patientCoords = extractCoordinates(request);

      if (!patientCoords) {
        console.error(
          `Invalid patient coordinates: ${requestId}`
        );
        return null;
      }

      const { lat: patientLat, lon: patientLon } =
        patientCoords;

      const creatorUid = request.userId;

      console.log(
        `Processing request ${requestId}; group=${patientGroup}`
      );

      // Older app profiles omit these flags; client defaults are true.
      // Explicit false values remain an opt-out.
      const donorsSnapshot = await db
        .collection("users")
        .where("isAvailableDonor", "==", true)
        .where("notificationsEnabled", "==", true)
        .get();

      if (donorsSnapshot.empty) {
        console.log("No eligible donor records found.");
        return null;
      }

      // Token -> donor details. A user may have several active phones.
      const tokenInfo = new Map();

      for (const doc of donorsSnapshot.docs) {
        const donor = doc.data();

        if (donor.isAvailableDonor === false || donor.notificationsEnabled === false) continue;

        if (
          (creatorUid && doc.id === creatorUid) ||
          (creatorUid && donor.userId === creatorUid)
        ) continue;

        if (!isBloodCompatible(donor.bloodGroup || "O+", patientGroup)) continue;

        const donorCoords = extractCoordinates(donor);
        if (!donorCoords) continue;

        const distance = calculateDistanceKm(
          patientLat,
          patientLon,
          donorCoords.lat,
          donorCoords.lon
        );
        if (distance > ALERT_RADIUS_KM) continue;

        const addToken = (tokenValue, deviceRef = null) => {
          if (typeof tokenValue !== "string" || tokenValue.trim().length <= 10) return;
          const token = tokenValue.trim();
          const existing = tokenInfo.get(token);
          if (existing) {
            existing.userIds.push(doc.id);
            existing.distanceKm = Math.min(existing.distanceKm, distance);
            if (deviceRef) existing.deviceRefs.push(deviceRef);
            else existing.legacyUserIds.push(doc.id);
          } else {
            tokenInfo.set(token, {
              distanceKm: distance,
              userIds: [doc.id],
              legacyUserIds: deviceRef ? [] : [doc.id],
              deviceRefs: deviceRef ? [deviceRef] : []
            });
          }
        };

        // Backward compatibility with the original single-token field.
        addToken(donor.fcmToken);

        // New multi-device token records.
        const devicesSnapshot = await db
          .collection("users")
          .doc(doc.id)
          .collection("devices")
          .get();
        devicesSnapshot.forEach((deviceDoc) => {
          const device = deviceDoc.data() || {};
          addToken(device.token, deviceDoc.ref.path);
        });
      }

      if (tokenInfo.size === 0) {
        console.log(
          `No eligible devices for request ${requestId}.`
        );
        return null;
      }

      const safeBags = Math.max(1, Math.min(10, Number(request.bagsCount) || 1));

      const baseData = {
        requestId: String(requestId),
        userId: String(creatorUid || ""),
        patientName: String(
          request.patientName || "জরুরি রোগী"
        ).slice(0, 120),
        bloodGroup: patientGroup,
        bagsCount: String(safeBags),
        locationName: String(
          request.locationName || "জরুরি বিভাগ / হাসপাতাল"
        ).slice(0, 200),
        whatsappNumber: String(
          request.whatsappNumber || ""
        ).slice(0, 25),
        reason: String(request.reason || "").slice(0, 300),
        latitude: String(patientLat),
        longitude: String(patientLon),
        alertType: "EMERGENCY_BLOOD_ALERT",
        timestamp: String(Date.now())
      };

      // Send in batches of up to 500 messages.
      const entries = Array.from(tokenInfo.entries());

      for (let i = 0; i < entries.length; i += 500) {
        const chunk = entries.slice(i, i + 500);

        const messages = chunk.map(([token, info]) => ({
          token,
          data: {
            ...baseData,
            distanceKm: info.distanceKm.toFixed(1)
          },
          android: {
            priority: "high",
            ttl: 30 * 60 * 1000
          }
        }));

        try {
          const response =
            await admin.messaging().sendEach(messages);

          console.log(
            `FCM batch: ${response.successCount} succeeded; ` +
            `${response.failureCount} failed.`
          );

          const invalidUserIds = [];
          const invalidDeviceRefs = [];

          const transientFailures = [];
          response.responses.forEach((result, index) => {
            if (result.success) return;

            const errorCode = result.error?.code;

            if (
              errorCode ===
                "messaging/invalid-registration-token" ||
              errorCode ===
                "messaging/registration-token-not-registered"
            ) {
              const [, info] = chunk[index];

              invalidUserIds.push(...info.legacyUserIds);
              invalidDeviceRefs.push(...info.deviceRefs);
            } else if ([
              "messaging/server-unavailable",
              "messaging/internal-error",
              "messaging/quota-exceeded",
              "messaging/unknown-error"
            ].includes(errorCode)) {
              transientFailures.push({ tokenIndex: index, errorCode });
            }
          });

          if (invalidUserIds.length > 0) {
            await pruneInvalidTokens(invalidUserIds);

            console.log(
              `Removed invalid tokens for ${invalidUserIds.length} user records.`
            );
          }

          if (invalidDeviceRefs.length > 0) {
            await pruneInvalidDeviceTokens(invalidDeviceRefs);
            console.log(`Removed ${invalidDeviceRefs.length} invalid device tokens.`);
          }

          if (transientFailures.length > 0) {
            throw new Error(`Transient FCM failures for request ${requestId}: ${JSON.stringify(transientFailures)}`);
          }
        } catch (error) {
          console.error(
            `FCM batch dispatch failed for request ${requestId}, batch ${i / 500}:`,
            error
          );
          const retryableCodes = [
            "messaging/server-unavailable",
            "messaging/internal-error",
            "messaging/quota-exceeded",
            "messaging/unknown-error"
          ];
          if (!error?.code || retryableCodes.includes(error.code)) throw error;
        }
      }

      return null;
    });

/**
 * V1 HTTP health check. No sensitive data is returned and responses must not be cached.
 */
exports.healthCheck = functions
  .region("europe-west1")
  .https
  .onRequest((req, res) => {
    res.set("Cache-Control", "no-store");
    res.status(200).json({
      status: "online",
      service: "blood-donor-alert-fcm-server",
      radiusKm: ALERT_RADIUS_KM,
      timestamp: new Date().toISOString()
    });
  });

/* ---------------------------------------------------------------------------
 * Donor health advice proxy (Gemini)
 *
 * The Gemini API key used to be compiled into the Android APK, where anyone
 * holding the APK could extract it and spend the project's quota. Requests now
 * go through this callable function instead:
 *   - caller must be signed in with Firebase Auth
 *   - caller must pass Firebase App Check (once enforcement is enabled)
 *   - input is strictly validated and size-limited
 *   - per-user rate limiting prevents quota abuse
 *   - the key lives only in the functions secret GEMINI_API_KEY
 * ------------------------------------------------------------------------- */

const GEMINI_PRIMARY_MODEL = "gemini-2.5-flash";
const GEMINI_FALLBACK_MODEL = "gemini-2.0-flash";
const CHAT_MAX_MESSAGE_CHARS = 1000;
const CHAT_MAX_HISTORY_ITEMS = 8;
const CHAT_MAX_HISTORY_CHARS = 2000;
const CHAT_RATE_WINDOW_MS = 60 * 1000;
const CHAT_RATE_MAX_REQUESTS = 12;

const CHAT_SYSTEM_INSTRUCTION = [
  'তুমি "ব্লাড ডোনার অ্যালার্ট" অ্যাপের একজন সহানুভূতিশীল, দায়িত্বশীল ও পেশাদার স্বাস্থ্য ও পুষ্টি পরামর্শক।',
  "তোমার দায়িত্ব: রক্তদাতাদের রক্তদানের পূর্বে ও পরবর্তীতে সঠিক পুষ্টি, খাবার, বিশ্রাম, সুস্থতা ও রক্তের গ্রুপ সম্পর্কিত প্রমাণভিত্তিক তথ্য সহজ, সাবলীল ও স্পষ্ট বাংলায় বুঝিয়ে বলা।",
  "চিকিৎসকের বিকল্প নও; জরুরি লক্ষণ থাকলে সরাসরি চিকিৎসকের শরণাপন্ন হতে বলবে।"
].join("\n");

function validateChatPayload(data) {
  if (!data || typeof data !== "object") {
    return { error: "অনুগ্রহ করে একটি প্রশ্ন লিখুন।" };
  }

  const message = typeof data.message === "string" ? data.message.trim() : "";
  if (message.length === 0 || message.length > CHAT_MAX_MESSAGE_CHARS) {
    return { error: "প্রশ্নটি খালি হতে পারবে না এবং ১০০০ অক্ষরের বেশি হতে পারবে না।" };
  }

  const rawHistory = Array.isArray(data.history) ? data.history : [];
  const history = [];
  for (const item of rawHistory.slice(-CHAT_MAX_HISTORY_ITEMS)) {
    if (!item || typeof item !== "object") continue;
    const role = item.role === "model" || item.role === "ai" ? "model" : "user";
    const text = typeof item.text === "string" ? item.text.slice(0, CHAT_MAX_HISTORY_CHARS) : "";
    if (text.trim().length === 0) continue;
    history.push({ role, text });
  }

  return { message, history };
}

/** Fixed-window per-user rate limit stored in Firestore (rules deny all client access). */
async function enforceChatRateLimit(uid) {
  const ref = db.collection("rate_limits").doc(uid);
  const now = Date.now();
  return db.runTransaction(async (tx) => {
    const snap = await tx.get(ref);
    const data = snap.exists ? snap.data() : {};
    const windowStart = typeof data.windowStart === "number" ? data.windowStart : 0;
    const count = typeof data.count === "number" ? data.count : 0;
    if (now - windowStart < CHAT_RATE_WINDOW_MS && count >= CHAT_RATE_MAX_REQUESTS) {
      return false;
    }
    const nextCount = now - windowStart < CHAT_RATE_WINDOW_MS ? count + 1 : 1;
    tx.set(ref, {
      windowStart: now - windowStart < CHAT_RATE_WINDOW_MS ? windowStart : now,
      count: nextCount,
      updatedAt: new Date(now)
    });
    return true;
  });
}

async function callGemini(model, apiKey, history, message) {
  const contents = history.map((h) => ({ role: h.role, parts: [{ text: h.text }] }));
  contents.push({ role: "user", parts: [{ text: message }] });

  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), 20000);
  try {
    const response = await fetch(
      `https://generativelanguage.googleapis.com/v1beta/models/${model}:generateContent`,
      {
        method: "POST",
        headers: { "Content-Type": "application/json", "x-goog-api-key": apiKey },
        body: JSON.stringify({
          systemInstruction: { parts: [{ text: CHAT_SYSTEM_INSTRUCTION }] },
          contents,
          generationConfig: { temperature: 0.7, topP: 0.95 }
        }),
        signal: controller.signal
      }
    );
    if (!response.ok) {
      return { ok: false, status: response.status };
    }
    const json = await response.json();
    const text = json?.candidates?.[0]?.content?.parts?.map((p) => p.text || "").join("").trim();
    if (!text) return { ok: false, status: 204 };
    return { ok: true, text };
  } catch (err) {
    return { ok: false, status: 0, error: err.message };
  } finally {
    clearTimeout(timer);
  }
}

exports.donorHealthAdvice = functions
  .region("europe-west1")
  .runWith({
    enforceAppCheck: true,
    secrets: ["GEMINI_API_KEY"],
    memory: "256MB",
    timeoutSeconds: 30
  })
  .https
  .onCall(async (data, context) => {
    if (!context.auth || !context.auth.uid) {
      throw new functions.https.HttpsError("unauthenticated", "স্বাস্থ্য সহায়তা পেতে সাইন ইন করুন।");
    }

    const parsed = validateChatPayload(data);
    if (parsed.error) {
      throw new functions.https.HttpsError("invalid-argument", parsed.error);
    }

    const apiKey = process.env.GEMINI_API_KEY;
    if (!apiKey) {
      console.error("GEMINI_API_KEY secret is not configured.");
      throw new functions.https.HttpsError("failed-precondition", "লাইভ এআই সেবা এখনো কনফিগার করা হয়নি।");
    }

    const allowed = await enforceChatRateLimit(context.auth.uid);
    if (!allowed) {
      throw new functions.https.HttpsError("resource-exhausted", "অনুগ্রহ করে কিছুক্ষণ অপেক্ষা করে আবার চেষ্টা করুন।");
    }

    for (const model of [GEMINI_PRIMARY_MODEL, GEMINI_FALLBACK_MODEL]) {
      const result = await callGemini(model, apiKey, parsed.history, parsed.message);
      if (result.ok) {
        return { text: result.text, model };
      }
      console.warn(`Gemini model ${model} failed with status ${result.status}`);
    }

    throw new functions.https.HttpsError("unavailable", "লাইভ এআই সার্ভিসে সাময়িক সংযোগ পাওয়া যায়নি।");
  });

// Exported for unit tests only (functions/index.test.js).
exports.__test = {
  validateChatPayload,
  isBloodCompatible,
  normalizeBloodGroup,
  calculateDistanceKm,
  isValidCoordinate
};
