/**
 * SafeHer Automatic Platform Detection & Release Security Validator
 * Works identically in browser (ES module) and Node.js unit tests.
 */

export function detectPlatform(env = {}) {
  const ua = String(env.userAgent || '');
  const platform = String(env.platform || '');
  const chPlatform = String(env.userAgentDataPlatform || '');
  const maxTouchPoints = Number(env.maxTouchPoints || 0);

  const combined = `${ua} ${platform} ${chPlatform}`.toLowerCase();

  // 1. Android (phone vs. tablet) — check before Linux because Android UA includes Linux
  if (/android/i.test(ua) || chPlatform.toLowerCase() === 'android') {
    const isMobile = /mobile/i.test(ua);
    return isMobile ? 'android_phone' : 'android_tablet';
  }

  // 2. iPadOS (explicit iPad UA OR Safari desktop-mode reporting Macintosh with multi-touch)
  if (
    /ipad/i.test(ua) ||
    (/macintosh/i.test(ua) && maxTouchPoints > 1) ||
    (platform === 'MacIntel' && maxTouchPoints > 1)
  ) {
    return 'ipad';
  }

  // 3. iPhone / iPod
  if (/iphone|ipod/i.test(ua) || chPlatform.toLowerCase() === 'ios') {
    return 'iphone';
  }

  // 4. Desktop operating systems
  if (/win32|win64|windows|wow64/i.test(combined)) {
    return 'windows';
  }
  if (/macintosh|mac os x|macos|macintel/i.test(combined)) {
    return 'macos';
  }
  if (/linux|x11|cros/i.test(combined)) {
    return 'linux';
  }

  return 'unknown';
}

export function getPlatformCategory(platformId) {
  if (platformId === 'android_phone' || platformId === 'android_tablet') return 'android';
  if (platformId === 'iphone' || platformId === 'ipad') return 'ios';
  return 'desktop';
}

export function isSecureHttpsUrl(rawUrl) {
  if (typeof rawUrl !== 'string' || !rawUrl.trim()) return false;
  try {
    const parsed = new URL(rawUrl.trim());
    return parsed.protocol === 'https:';
  } catch {
    return false;
  }
}

export function validateAndroidRelease(manifest) {
  if (!manifest || typeof manifest !== 'object') {
    return { valid: false, status: 'invalid', reason: 'Missing Android manifest.' };
  }
  if (manifest.buildType !== 'release' || manifest.signed !== true) {
    return {
      valid: false,
      status: 'blocked_unsigned_or_debug',
      reason: 'Only signed production release APKs may be distributed.'
    };
  }
  if (!manifest.downloadUrl) {
    return {
      valid: true,
      status: 'pending_release',
      reason: 'Signed production APK URL has not been published yet.'
    };
  }
  if (!isSecureHttpsUrl(manifest.downloadUrl)) {
    return {
      valid: false,
      status: 'invalid_url',
      reason: 'Android download URL must use HTTPS.'
    };
  }
  const lower = manifest.downloadUrl.toLowerCase();
  if (lower.includes('debug') || lower.endsWith('.ipa')) {
    return {
      valid: false,
      status: 'blocked_wrong_artifact',
      reason: 'Debug APKs and iOS packages cannot be served as Android production releases.'
    };
  }
  if (!lower.endsWith('.apk')) {
    return {
      valid: false,
      status: 'invalid_artifact',
      reason: 'Android direct download URL must point to a signed .apk file.'
    };
  }
  if (typeof manifest.sha256 !== 'string' || !/^[a-f0-9]{64}$/i.test(manifest.sha256.trim())) {
    return {
      valid: false,
      status: 'missing_checksum',
      reason: 'Signed Android release requires a verified 64-character SHA-256 checksum.'
    };
  }
  return { valid: true, status: 'ready', url: manifest.downloadUrl.trim(), sha256: manifest.sha256.trim() };
}

export function validateIosRelease(manifest) {
  if (!manifest || typeof manifest !== 'object') {
    return { valid: false, status: 'invalid', reason: 'Missing iOS manifest.' };
  }
  const candidateUrl = manifest.appStoreUrl || manifest.testFlightUrl || null;
  if (!candidateUrl) {
    return {
      valid: true,
      status: 'pending_release',
      reason: 'Apple App Store / TestFlight link has not been published yet.'
    };
  }
  if (!isSecureHttpsUrl(candidateUrl)) {
    return {
      valid: false,
      status: 'invalid_url',
      reason: 'iOS installation link must use HTTPS.'
    };
  }
  const parsed = new URL(candidateUrl.trim());
  const host = parsed.hostname.toLowerCase();
  if (parsed.pathname.toLowerCase().endsWith('.ipa') || parsed.pathname.toLowerCase().endsWith('.apk')) {
    return {
      valid: false,
      status: 'blocked_direct_ipa',
      reason: 'Direct IPA or APK downloads are prohibited for consumer iOS distribution.'
    };
  }
  const isAppStore = host === 'apps.apple.com' || host.endsWith('.apps.apple.com');
  const isTestFlight = host === 'testflight.apple.com';
  if (!isAppStore && !isTestFlight) {
    return {
      valid: false,
      status: 'untrusted_ios_host',
      reason: 'iOS installation URL must point to apps.apple.com or testflight.apple.com.'
    };
  }
  return {
    valid: true,
    status: isAppStore ? 'ready_app_store' : 'ready_testflight',
    url: candidateUrl.trim(),
    channel: isAppStore ? 'app_store' : 'testflight'
  };
}

export function resolveDownloadAction(platformId, androidManifest, iosManifest) {
  const category = getPlatformCategory(platformId);
  const androidState = validateAndroidRelease(androidManifest);
  const iosState = validateIosRelease(iosManifest);

  if (category === 'android') {
    return {
      mode: 'android',
      primaryActionLabel: androidState.status === 'ready' ? 'Download for Android (APK)' : 'Android Release Pending',
      showAndroid: true,
      showIos: false,
      showQrCodes: false,
      androidState,
      iosState
    };
  }

  if (category === 'ios') {
    const label = iosState.status === 'ready_app_store'
      ? 'Download on the App Store'
      : iosState.status === 'ready_testflight'
        ? 'Install via Apple TestFlight'
        : 'iOS App Store / TestFlight Pending';
    return {
      mode: 'ios',
      primaryActionLabel: label,
      showAndroid: false,
      showIos: true,
      showQrCodes: false,
      androidState,
      iosState
    };
  }

  return {
    mode: 'desktop',
    primaryActionLabel: 'Choose Your Mobile Platform',
    showAndroid: true,
    showIos: true,
    showQrCodes: true,
    androidState,
    iosState
  };
}
