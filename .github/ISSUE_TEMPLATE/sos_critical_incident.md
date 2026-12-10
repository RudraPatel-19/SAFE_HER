---
name: Critical SOS / Safety Incident Defect
about: Highest-priority defect affecting SOS activation, 4-digit PIN, live location, or emergency alerts
title: "[SOS-CRITICAL]: "
labels: ["sos-critical", "bug"]
assignees: ""
---

## Emergency Impact Summary
Describe exactly how SOS activation, PIN verification, emergency persistence, location capture, or guardian alerting failed.

## Platform & Environment
- **Platform:** Android / iOS / Firebase Backend
- **Application Version:** (e.g., `1.0.0` Build `1`)
- **OS & Device Model:** (Physical device strongly preferred)
- **Connectivity State:** Online / Offline / Weak Signal
- **Permissions Granted:** Location (Precise/Approx/Denied), Notifications (Granted/Denied), Bluetooth (On/Off)

## SOS Lifecycle Stage Where Failure Occurred
- [ ] 1. SOS initiated (button / countdown / cancel)
- [ ] 2. SOS event recorded (local queue / Firestore `emergency_events`)
- [ ] 3. Emergency notification requested
- [ ] 4. Notification delivery status updated
- [ ] 5. Location-sharing status updated
- [ ] 6. Emergency event completed or cancelled (Normal / Duress / Incorrect PIN handling)

## Steps to Reproduce
1. ...
2. ...

## Expected Safety Behavior
...

## Actual Behavior
...

## Redacted Logs / Evidence
> **NEVER** attach raw GPS coordinates, emergency contact numbers, auth tokens, or real user PINs.
