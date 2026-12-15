/**
 * Firebase Cloud Functions v1
 * Blood Donor Alert - 30km Radius Filtering
 */

const functions = require("firebase-functions");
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

      // Find available donors who enabled notifications.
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

        if (
          (creatorUid && doc.id === creatorUid) ||
          (creatorUid && donor.userId === creatorUid)
        ) continue;

        if (!isBloodCompatible(donor.bloodGroup, patientGroup)) continue;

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
            ttl: 3600 * 1000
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
        } catch (error) {
          console.error(
            "FCM batch dispatch failed:",
            error
          );
        }
      }

      return null;
    });

/**
 * V1 HTTP health check.
 */
exports.healthCheck = functions
  .region("europe-west1")
  .https
  .onRequest((req, res) => {
    res.status(200).json({
      status: "online",
      service: "blood-donor-alert-fcm-server",
      radiusKm: ALERT_RADIUS_KM,
      timestamp: new Date().toISOString()
    });
  });
