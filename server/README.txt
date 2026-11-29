SPARROW CONTROL PLANE + COMMUNITY NODE — SINGLE VPS / COOLIFY

Target host: 77.216.143.152
Directory remains deployed as its existing Coolify application.
These two applications are intended to run beside it on the SAME VPS.

Domains:
- Control Plane: https://control-plane-77-216-143-152.sslip.io
- Community Node: https://node-77-216-143-152.sslip.io
- Existing Directory: https://directory-77.216.143.152.sslip.io

IMPORTANT:
1. This bundle has not been deployed or validated against your live Coolify server.
2. Keep all existing persistent volumes. Never delete or recreate them.
3. The two Compose files attach their public Caddy containers to the existing Docker network named "coolify". This assumes that network exists on your Coolify host.
4. Configure each Coolify Compose resource's domain to its Caddy container on port 80:
   - Control Plane resource: control-plane-77-216-143-152.sslip.io -> port 80
   - Community Node resource: node-77-216-143-152.sslip.io -> port 80
5. The Compose build context is ../.. and Dockerfile is server/Dockerfile. Keep the existing repository paths and compose file locations:
   - server/control-plane/docker-compose.yml
   - server/community-node/docker-compose.yml
6. The files Caddyfile and index.html must remain beside their respective Compose files.
7. Directory registration proof mount is preserved in the Control Plane Compose. Keep the existing directory-registration-proofs folder/file mount if your current deployment uses it.
8. Do not expose internal database, Redis, registry, presence, mailbox, federation, or gateway ports publicly.

This bundle uses internal service defaults so the Compose files do not require manually entering database/Redis passwords or endpoint variables. PostgreSQL and Redis are passwordless only on their private, per-application Docker networks; their ports are not published to the host. Do not attach untrusted containers to those networks.

Deploy order:
A. Control Plane
B. Community Node

After each deploy, inspect the service logs in Coolify. A successful Compose start alone does not prove that the Community Node registered successfully with the Control Plane.

Existing volumes are deliberately named in the Compose files. If your currently deployed resources use different volume names, do NOT deploy this bundle until the volume names are reconciled, or Docker may create empty replacement volumes and the services may appear to lose their data.
