SPARROW DIRECTORY + PHONE VERIFIER — COOLIFY AUTOMATIC INITIALIZATION

This bundle replaces the existing files in:
  server/control-plane-directory/

Files to replace:
  docker-compose.yml
  Dockerfile
  coolify-entrypoint.sh

No terminal commands are required on the VPS.

AUTOMATIC BEHAVIOR
- Directory signing key is created once in the existing persistent directory-state volume.
- Directory admin token is generated and persisted if no token is supplied.
- Phone verifier starts automatically; it is no longer hidden behind a Compose profile.
- Phone verifier waits for a valid Firebase service-account JSON file.
- Phone verifier keys are generated once in phone-verifier-state.
- Phone verifier certificate is generated automatically using the Directory signing key.
- The Directory signing-key volume is mounted read-only into phone-verifier.
- The phone verifier certificate and keys persist in phone-verifier-state.

ONE REQUIRED MANUAL SECRET
Google does not allow an app to create its own Firebase Admin service-account credential. The operator must download the JSON once from Firebase Console > Project settings > Service accounts > Generate new private key.

After replacing the files and reloading the Compose configuration in Coolify:
1. Open the Directory resource > Persistent Storages.
2. Find the file mount targeting /run/firebase-admin.json for the phone-verifier component.
3. Edit/upload the Firebase service-account JSON contents there and save.
4. Redeploy.

The phone-verifier container waits until that file contains a valid service-account JSON. Once it is present, key initialization and certification happen automatically. Do not upload the JSON to GitHub.

IMPORTANT
- Keep the existing directory-state volume. It contains the live Directory signing key and database.
- Keep the phone-verifier-state volume after the first successful startup. It contains the verifier's private keys and quota state.
- Do not expose port 9081 (Directory admin) or 9082 (phone verifier) directly to the public internet.
- The public Directory domain remains routed to directory:9080.
- This bundle is a proposed configuration replacement. It has not been deployed to the user's Coolify instance or tested against that live instance.
