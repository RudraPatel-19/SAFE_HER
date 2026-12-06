## Summary
Describe what this PR changes and why.

## Related Issues
Closes #

## Type of Change
- [ ] Bug fix
- [ ] New feature
- [ ] Refactor / project organization
- [ ] Security or Firestore rules change
- [ ] Documentation update

## Verification Checklist
- [ ] Unit tests pass (`./gradlew :app:testDebugUnitTest --tests "com.example.ExampleUnitTest" --tests "com.example.SecurityHardeningTest" --tests "com.example.PerformanceAndResilienceTest" --tests "com.example.SafeHerQaSuiteTest"`)
- [ ] Debug APK builds cleanly (`./gradlew :app:assembleDebug`)
- [ ] No hardcoded secrets, API keys, or keystores added
- [ ] UI follows Material 3 theme tokens (`MaterialTheme.colorScheme` / `MaterialTheme.typography`)
- [ ] Accessible labels (`contentDescription`) and `testTag` attributes preserved or added
- [ ] Offline fallback behavior verified (if applicable)

## Screenshots / Notes
Add before/after screenshots for UI changes.
