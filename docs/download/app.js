import {
  detectPlatform,
  resolveDownloadAction
} from './device-detector.js';

const PLATFORM_LABELS = {
  android_phone: 'Android Phone Detected',
  android_tablet: 'Android Tablet Detected',
  iphone: 'iPhone (iOS) Detected',
  ipad: 'iPad (iPadOS) Detected',
  windows: 'Windows Desktop Detected',
  macos: 'macOS Desktop Detected',
  linux: 'Linux Desktop Detected',
  unknown: 'Desktop / Other Device'
};

const FALLBACK_ANDROID = {
  platform: 'android',
  appName: 'SafeHer',
  packageId: 'com.aistudio.safeher.vxqrmk',
  versionName: '1.0.0',
  versionCode: 1,
  minAndroidVersion: 'Android 7.0 (API 24)',
  releaseDate: '2026-12-10',
  buildType: 'release',
  signed: true,
  downloadUrl: null,
  fileSizeLabel: 'Published upon signed release',
  sha256: null,
  releaseNotes: [
    'Signed production Android APK release.',
    'Continue with Google + Email/Password authentication.',
    'Emergency SOS, 4-digit Normal & Duress PINs, and Safe Routes.'
  ],
  permissionsSummary: [
    'Location for SOS GPS capture and Safe Routes.',
    'Notifications for emergency and guardian alerts.',
    'Optional Bluetooth for offline BLE relay.'
  ]
};

const FALLBACK_IOS = {
  platform: 'ios',
  appName: 'SafeHer',
  bundleId: 'com.safeher.ios.app',
  versionName: '1.0.0',
  buildNumber: '1',
  minIosVersion: 'iOS 17.0',
  releaseDate: '2026-12-10',
  appStoreUrl: null,
  testFlightUrl: null,
  releaseNotes: [
    'Distributed exclusively via Apple App Store or Apple TestFlight.',
    'Sign in with Apple + shared Firebase backend.'
  ],
  requirementsSummary: [
    'Install directly from App Store or TestFlight — no developer tools required.',
    'Direct IPA downloads are not offered.'
  ]
};

async function loadJson(path, fallback) {
  try {
    const res = await fetch(path, { cache: 'no-store' });
    if (!res.ok) return fallback;
    return await res.json();
  } catch {
    return fallback;
  }
}

function setText(id, value) {
  const el = document.getElementById(id);
  if (el) el.textContent = value;
}

function renderList(id, items) {
  const list = document.getElementById(id);
  if (!list) return;
  list.replaceChildren();
  (items || []).forEach((entry) => {
    const li = document.createElement('li');
    li.textContent = String(entry);
    list.appendChild(li);
  });
}

function configureButton(buttonId, statusId, state, readyLabel, pendingLabel) {
  const btn = document.getElementById(buttonId);
  const note = document.getElementById(statusId);
  if (!btn || !note) return;

  if (state.status === 'ready' || state.status === 'ready_app_store' || state.status === 'ready_testflight') {
    btn.textContent = readyLabel;
    btn.setAttribute('href', state.url);
    btn.classList.remove('disabled');
    btn.removeAttribute('aria-disabled');
    note.textContent = state.sha256
      ? `Verified HTTPS signed release · SHA-256: ${state.sha256}`
      : 'Verified official Apple HTTPS installation link.';
  } else {
    btn.textContent = pendingLabel;
    btn.removeAttribute('href');
    btn.classList.add('disabled');
    btn.setAttribute('aria-disabled', 'true');
    note.textContent = state.reason || 'Official signed release link will appear here once published.';
  }
}

function renderQrPlaceholderOrLink(containerId, state, platformName) {
  const box = document.getElementById(containerId);
  if (!box) return;
  box.replaceChildren();

  const heading = document.createElement('strong');
  heading.textContent = `${platformName} Mobile QR Link`;
  box.appendChild(heading);

  const p = document.createElement('p');
  p.style.margin = '6px 0 0';
  if (state.url) {
    p.textContent = `Verified HTTPS URL ready for QR scan: ${state.url}`;
  } else {
    p.textContent = `QR code activates automatically once a verified HTTPS ${platformName} release URL is configured in releases/${platformName.toLowerCase()}/latest.json.`;
  }
  box.appendChild(p);
}

function applyView(platformId, androidManifest, iosManifest) {
  const resolved = resolveDownloadAction(platformId, androidManifest, iosManifest);
  setText('detected-device-pill', PLATFORM_LABELS[platformId] || PLATFORM_LABELS.unknown);

  const androidCard = document.getElementById('android-card');
  const iosCard = document.getElementById('ios-card');
  const androidQr = document.getElementById('android-qr-box');
  const iosQr = document.getElementById('ios-qr-box');

  androidCard.classList.toggle('hidden', !resolved.showAndroid);
  iosCard.classList.toggle('hidden', !resolved.showIos);
  androidQr.classList.toggle('hidden', !resolved.showQrCodes);
  iosQr.classList.toggle('hidden', !resolved.showQrCodes);

  // Android metadata
  setText('android-version', `v${androidManifest.versionName} (Build ${androidManifest.versionCode})`);
  setText('android-min-os', androidManifest.minAndroidVersion || 'Android 7.0+');
  setText('android-size', androidManifest.fileSizeLabel || 'Pending signed release');
  setText('android-date', androidManifest.releaseDate || 'Pending');
  renderList('android-permissions', androidManifest.permissionsSummary);
  configureButton(
    'android-download-btn',
    'android-status-note',
    resolved.androidState,
    'Download for Android (Signed APK)',
    'Signed Android APK Pending Release'
  );
  renderQrPlaceholderOrLink('android-qr-box', resolved.androidState, 'Android');

  // iOS metadata
  setText('ios-version', `v${iosManifest.versionName} (Build ${iosManifest.buildNumber})`);
  setText('ios-min-os', iosManifest.minIosVersion || 'iOS 17.0+');
  setText('ios-channel', resolved.iosState.channel === 'app_store'
    ? 'Apple App Store'
    : resolved.iosState.channel === 'testflight'
      ? 'Apple TestFlight'
      : 'App Store / TestFlight (Pending)');
  setText('ios-date', iosManifest.releaseDate || 'Pending');
  renderList('ios-notes', iosManifest.releaseNotes);
  configureButton(
    'ios-install-btn',
    'ios-status-note',
    resolved.iosState,
    resolved.iosState.status === 'ready_app_store'
      ? 'Download on the App Store'
      : 'Install on iPhone via TestFlight',
    'App Store / TestFlight Pending Release'
  );
  renderQrPlaceholderOrLink('ios-qr-box', resolved.iosState, 'iOS');
}

async function init() {
  const detected = detectPlatform({
    userAgent: navigator.userAgent,
    platform: navigator.platform,
    userAgentDataPlatform: navigator.userAgentData?.platform || '',
    maxTouchPoints: navigator.maxTouchPoints || 0
  });

  const [androidManifest, iosManifest] = await Promise.all([
    loadJson('../../releases/android/latest.json', FALLBACK_ANDROID),
    loadJson('../../releases/ios/latest.json', FALLBACK_IOS)
  ]);

  let currentMode = detected;
  applyView(currentMode, androidManifest, iosManifest);

  document.querySelectorAll('[data-platform-override]').forEach((btn) => {
    btn.addEventListener('click', () => {
      const target = btn.getAttribute('data-platform-override');
      currentMode = target === 'auto' ? detected : target;
      document.querySelectorAll('[data-platform-override]').forEach((b) => {
        b.setAttribute('aria-pressed', b === btn ? 'true' : 'false');
      });
      applyView(currentMode, androidManifest, iosManifest);
    });
  });
}

init();
