# Sparrow Directory — Coolify deployment

The standard Directory deployment requires **no manually added environment variables**. Compose supplies defaults.

## Coolify

1. Create a Docker Compose resource from the Sparrow repository.
2. Set the base directory to `server/control-plane-directory`.
3. Set the Compose file to `docker-compose.yml`.
4. Leave the Environment Variables section empty for a standard deployment.
5. Deploy.
6. Configure the Coolify domain to forward HTTPS traffic to the Directory container on port `9080`. Do not expose port `9081`; it is the loopback-only administrator listener.

The signing key and SQLite database are stored in the persistent volume `sparrow-central-directory-state`. Keep this volume when redeploying.

## Administrator token

If `SPARROW_DIRECTORY_ADMIN_TOKEN` is not supplied, the entrypoint generates a strong random token on first start and stores it in `/state/admin-token` on the persistent volume. The token is not printed into deployment logs. It can be read from inside the container when an administrator operation is needed. The admin HTTP listener remains bound to `127.0.0.1:9081`.

## Optional phone verification

Phone verification is not started by default. It requires the Firebase Admin service-account JSON and Directory-certified phone-key certificate as mounted files, plus enabling the Compose `phone-verification` profile. Do not paste credential JSON into environment variables.

## Optional standalone proxy

The `standalone-proxy` profile is not needed when using Coolify's built-in proxy. Leave it disabled.

These files are configuration templates; deployment in Coolify has not been performed or verified.
