# RYM-USIX identity migration plan

This document separates visible product branding from identifiers that are coupled to authentication, installed-app continuity, and backend data.

## Current state confirmed in source

| Layer | Current identifier | Migration status |
|---|---|---|
| Product/display name | RYM-USIX | Applied to visible Android and desktop labels |
| Android application ID | `com.auralis.music` | Retain until a new Firebase Android app and OAuth clients are provisioned |
| Android namespace / Kotlin packages | `com.auralis.music` | Retain; source package refactor is independent from the application ID |
| Android URL scheme | `com.auralis.music` | Retain until deep links and OAuth redirect handlers are migrated together |
| Firebase project | `auralis-70cf8` | Ownership and authorization must be confirmed before reuse or replacement |
| Cloudflare Worker | `auralis-connect` | Retain until a new Worker, bindings, Durable Object namespaces, secrets, and routes are provisioned |
| Desktop macOS bundle ID | `com.auralis.music` | Retain until signing, update identity, and distribution are planned |
| Notch helper bundle ID | `com.auralis.music.notch` | Retain until helper bundle and signing migration are tested |

## Required migration sequence

1. **Confirm ownership and destination accounts**
   - Confirm whether the existing Firebase project and Cloudflare account are controlled by the RYM-USIX owner and authorized for this fork.
   - If not, create a new Firebase project and a separate Cloudflare Worker environment. Do not copy credentials from the upstream project.
2. **Provision Firebase**
   - Register the final Android application ID as an Android app in the new Firebase project.
   - Register new SHA-1/SHA-256 fingerprints and OAuth clients; update Google Sign-In client IDs.
   - Provision Firestore, Authentication providers, rules, indexes, and messaging configuration.
   - Prepare a data migration and account re-authentication strategy. Firebase UIDs and provider identities must not be assumed portable.
3. **Provision Cloudflare**
   - Create a new Worker with a RYM-USIX name and production/staging environments.
   - Recreate Durable Object namespaces and migrations, rate-limit namespaces, routes, environment variables, and secrets.
   - Update Firebase token audience/project verification and app endpoint configuration together.
   - Never point the new app at old production storage unless ownership, access, and data migration are approved.
4. **Migrate Android identifiers**
   - Change `applicationId`, then namespace and Kotlin packages only if desired.
   - Update manifest components, generated BuildConfig references, deep links, OAuth redirect handling, Firebase config, notification channels, and app links.
   - Test clean install, update install, sign-in, push notifications, Connect, Listen Together, and account sync.
5. **Migrate desktop identities**
   - Update macOS bundle IDs, helper bundle IDs, Windows installer metadata, signing, updater channels, app-data directories, and release artifact names as one release plan.
6. **Release and verify**
   - Build signed artifacts, run automated tests, verify authentication and backend calls in staging, and only then publish.
   - Keep the previous app identity and backend available during a planned transition if existing users must continue receiving updates.

## Explicitly not changed by the branding pass

Package IDs, URL schemes, Firebase project IDs, Worker names, Durable Object namespaces, OAuth clients, signing identities, and existing user data remain unchanged. Renaming these in source alone would not migrate the corresponding external services and could break sign-in, updates, or user data access.

## Owner decisions required before the breaking migration

- Final Android package ID (must be globally unique and selected before public distribution).
- Firebase project ownership / new project ID.
- Cloudflare account and Worker deployment target.
- Whether existing users need an in-place update path or a separate RYM-USIX installation.
- Final macOS bundle ID and Windows update channel.
