import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve, dirname } from 'node:path';
import { fileURLToPath } from 'node:url';

import {
  detectPlatform,
  getPlatformCategory,
  isSecureHttpsUrl,
  validateAndroidRelease,
  validateIosRelease,
  resolveDownloadAction
} from '../../docs/download/device-detector.js';

const __dirname = dirname(fileURLToPath(import.meta.url));
const repoRoot = resolve(__dirname, '../..');

const VALID_SHA256 = 'a'.repeat(64);
const READY_ANDROID = {
  buildType: 'release',
  signed: true,
  downloadUrl: 'https://github.com/example/SafeHer/releases/download/v1.0.0/SafeHer-v1.0.0-release.apk',
  sha256: VALID_SHA256
};
const READY_IOS_STORE = {
  appStoreUrl: 'https://apps.apple.com/app/safeher/id1234567890',
  testFlightUrl: null
};
const READY_IOS_TF = {
  appStoreUrl: null,
  testFlightUrl: 'https://testflight.apple.com/join/SafeHerBeta'
};

test('detectPlatform accurately classifies all target devices', () => {
  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (Linux; Android 15; Pixel 9) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36'
    }),
    'android_phone'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (Linux; Android 14; SM-X910) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36'
    }),
    'android_tablet'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (iPhone; CPU iPhone OS 18_1 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.1 Mobile/15E148 Safari/604.1'
    }),
    'iphone'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (iPad; CPU OS 18_0 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Mobile/15E148 Safari/604.1'
    }),
    'ipad'
  );

  // iPadOS Safari desktop-mode User-Agent reports Macintosh with maxTouchPoints > 1
  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (Macintosh; Intel Mac OS X 10_15_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15',
      platform: 'MacIntel',
      maxTouchPoints: 5
    }),
    'ipad'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
      platform: 'Win32',
      maxTouchPoints: 0
    }),
    'windows'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (Macintosh; Intel Mac OS X 14_7) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.0 Safari/605.1.15',
      platform: 'MacIntel',
      maxTouchPoints: 0
    }),
    'macos'
  );

  assert.equal(
    detectPlatform({
      userAgent: 'Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36',
      platform: 'Linux x86_64',
      maxTouchPoints: 0
    }),
    'linux'
  );

  assert.equal(detectPlatform({}), 'unknown');
});

test('getPlatformCategory maps devices into android, ios, or desktop', () => {
  assert.equal(getPlatformCategory('android_phone'), 'android');
  assert.equal(getPlatformCategory('android_tablet'), 'android');
  assert.equal(getPlatformCategory('iphone'), 'ios');
  assert.equal(getPlatformCategory('ipad'), 'ios');
  assert.equal(getPlatformCategory('windows'), 'desktop');
  assert.equal(getPlatformCategory('macos'), 'desktop');
  assert.equal(getPlatformCategory('linux'), 'desktop');
  assert.equal(getPlatformCategory('unknown'), 'desktop');
});

test('isSecureHttpsUrl rejects non-HTTPS and malformed URLs', () => {
  assert.equal(isSecureHttpsUrl('https://apps.apple.com/app/id123'), true);
  assert.equal(isSecureHttpsUrl('http://example.com/app.apk'), false);
  assert.equal(isSecureHttpsUrl('javascript:alert(1)'), false);
  assert.equal(isSecureHttpsUrl(''), false);
  assert.equal(isSecureHttpsUrl(null), false);
});

test('validateAndroidRelease blocks debug, unsigned, HTTP, non-APK, and missing SHA-256', () => {
  assert.equal(validateAndroidRelease(READY_ANDROID).status, 'ready');

  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, buildType: 'debug' }).status,
    'blocked_unsigned_or_debug'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, signed: false }).status,
    'blocked_unsigned_or_debug'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, downloadUrl: 'http://example.com/SafeHer-release.apk' }).status,
    'invalid_url'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, downloadUrl: 'https://example.com/app-debug.apk' }).status,
    'blocked_wrong_artifact'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, downloadUrl: 'https://example.com/SafeHer.ipa' }).status,
    'blocked_wrong_artifact'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, downloadUrl: 'https://example.com/SafeHer.zip' }).status,
    'invalid_artifact'
  );
  assert.equal(
    validateAndroidRelease({ ...READY_ANDROID, sha256: 'short' }).status,
    'missing_checksum'
  );
  assert.equal(
    validateAndroidRelease({ buildType: 'release', signed: true, downloadUrl: null, sha256: null }).status,
    'pending_release'
  );
});

test('validateIosRelease blocks raw IPA, APK, HTTP, and untrusted hosts while accepting Apple URLs', () => {
  assert.equal(validateIosRelease(READY_IOS_STORE).status, 'ready_app_store');
  assert.equal(validateIosRelease(READY_IOS_TF).status, 'ready_testflight');

  assert.equal(
    validateIosRelease({ appStoreUrl: 'https://example.com/SafeHer.ipa' }).status,
    'blocked_direct_ipa'
  );
  assert.equal(
    validateIosRelease({ appStoreUrl: 'https://example.com/SafeHer.apk' }).status,
    'blocked_direct_ipa'
  );
  assert.equal(
    validateIosRelease({ appStoreUrl: 'http://apps.apple.com/app/id123' }).status,
    'invalid_url'
  );
  assert.equal(
    validateIosRelease({ appStoreUrl: 'https://evil.example.com/install' }).status,
    'untrusted_ios_host'
  );
  assert.equal(
    validateIosRelease({ appStoreUrl: null, testFlightUrl: null }).status,
    'pending_release'
  );
});

test('resolveDownloadAction shows only Android on Android, only iOS on iOS, and both + QR on Desktop', () => {
  const androidView = resolveDownloadAction('android_phone', READY_ANDROID, READY_IOS_STORE);
  assert.equal(androidView.mode, 'android');
  assert.equal(androidView.showAndroid, true);
  assert.equal(androidView.showIos, false);
  assert.equal(androidView.showQrCodes, false);
  assert.equal(androidView.primaryActionLabel, 'Download for Android (APK)');

  const iosView = resolveDownloadAction('iphone', READY_ANDROID, READY_IOS_STORE);
  assert.equal(iosView.mode, 'ios');
  assert.equal(iosView.showAndroid, false);
  assert.equal(iosView.showIos, true);
  assert.equal(iosView.showQrCodes, false);
  assert.equal(iosView.primaryActionLabel, 'Download on the App Store');

  const ipadTfView = resolveDownloadAction('ipad', READY_ANDROID, READY_IOS_TF);
  assert.equal(ipadTfView.mode, 'ios');
  assert.equal(ipadTfView.primaryActionLabel, 'Install via Apple TestFlight');

  const desktopView = resolveDownloadAction('windows', READY_ANDROID, READY_IOS_STORE);
  assert.equal(desktopView.mode, 'desktop');
  assert.equal(desktopView.showAndroid, true);
  assert.equal(desktopView.showIos, true);
  assert.equal(desktopView.showQrCodes, true);
});

test('repository release manifests on disk are valid JSON with no fabricated or debug URLs', () => {
  const androidManifest = JSON.parse(
    readFileSync(resolve(repoRoot, 'releases/android/latest.json'), 'utf8')
  );
  const iosManifest = JSON.parse(
    readFileSync(resolve(repoRoot, 'releases/ios/latest.json'), 'utf8')
  );

  const androidValidation = validateAndroidRelease(androidManifest);
  assert.equal(androidValidation.valid, true);
  assert.ok(['pending_release', 'ready'].includes(androidValidation.status));
  assert.equal(androidManifest.packageId, 'com.aistudio.safeher.vxqrmk');

  const iosValidation = validateIosRelease(iosManifest);
  assert.equal(iosValidation.valid, true);
  assert.ok(['pending_release', 'ready_app_store', 'ready_testflight'].includes(iosValidation.status));
  assert.equal(iosManifest.bundleId, 'com.safeher.ios.app');
});
