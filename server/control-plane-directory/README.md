# Sparrow Directory — Coolify environment configuration

These files configure the independent Directory service using Compose environment variables. They are templates, not deployment-tested files.


## Coolify setup

1. Create a Coolify Compose resource from the Sparrow repository, pointing its base directory to `server/control-plane-directory`.
2. Use `docker-compose.yml` as the Compose file.
3. Add the variables from `.env.coolify.example` in Coolify's Environment Variables section. Do not copy the example admin token; replace it with a unique random token (minimum 32 characters).
4. Keep the Directory's signing-key and database paths on the named persistent volume. Do not change or delete `DIRECTORY_STATE_VOLUME_NAME` after initial deployment unless migrating data deliberately.
5. Route the public Directory domain in Coolify's proxy to container port `9080`. The admin listener is loopback-only inside the container on port `9081`; do not publish or proxy it.
6. Leave the `standalone-proxy` profile disabled if using Coolify's built-in proxy. It is only for a separate Caddy deployment where ports 80/443 are directly available.

## Optional phone verification

- Configure the Firebase Admin service-account JSON and the Directory-certified phone keys as file mounts. Do not paste the JSON credential contents into ordinary environment variables.
- Set `PHONE_KEYS_CERTIFICATE_HOST_FILE` and `FIREBASE_ADMIN_HOST_FILE` to the mounted file paths available to the Compose deployment.
- Enable the `phone-verification` profile only when those files are present and phone verification is configured.
- The verifier uses port `9082` inside the Compose network. It is not exposed publicly; route through the intended relay path only.

## Notes

- Compose environment variables configure container settings and values. They do not change the service's API behavior or make the admin listener public.
- The Docker build context must include the Directory `Dockerfile`, `requirements.txt`, and service source files. For Coolify, use the Directory folder as the base directory so `DIRECTORY_BUILD_CONTEXT=.` resolves correctly.
- YAML syntax was checked, but Docker Compose interpolation/profile behavior and actual deployment have not been verified here.
