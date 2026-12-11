/**
 * Firebase Auth Blocking Functions for Supabase Third-Party Auth integration.
 *
 * Supabase PostgREST & Storage evaluate `TO authenticated` Row Level Security policies
 * by reading the `role` claim from the incoming Firebase ID token JWT.
 *
 * Deploy to Firebase project `gen-lang-client-0178664543` (requires Firebase Auth with Identity Platform):
 *   firebase deploy --only functions:beforeUserCreated,functions:beforeUserSignedIn
 */
const { beforeUserCreated, beforeUserSignedIn } = require("firebase-functions/v2/identity");

exports.beforeUserCreated = beforeUserCreated(() => {
  return {
    customClaims: {
      role: "authenticated",
    },
  };
});

exports.beforeUserSignedIn = beforeUserSignedIn(() => {
  return {
    customClaims: {
      role: "authenticated",
    },
  };
});
