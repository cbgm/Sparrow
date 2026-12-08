# Coolify environments and automatic deployment

This page is for the Sparrow project's own setup: two Coolify environments that deploy by themselves, one from
every push and one from every version tag. To install a network with Coolify, follow
[Installing with Coolify](install-coolify.md) first; this page only describes what differs. Two environments
run side by side:

| Environment | Branch of the resources | Deploys (Coolify Auto Deploy) |
|---|---|---|
| **develop** | `development-directory`, `development-control-plane`, `development-community-node` | every push to `develop` or to any branch made from it: `deploy-servers.yml` moves only the branches of the servers it changes |
| **production** | `production-directory`, `production-control-plane`, `production-community-node` | every version tag `v*`: `release.yml` moves only the branches of the servers it changes |

Coolify pulls every image CI publishes and builds nothing, so a deployment and every redeployment after a changed
variable take about a minute and a half. Nothing has to be set up in GitHub: Coolify's GitHub App
delivers the pushes, and the two workflows move these branches with their own token. In develop the push moved
last is the one running, per server. Never commit to the `development-*` or `production-*` branches yourself.

The files used:

| Server | Compose Location | Domain on service |
|---|---|---|
| Directory | `/server/control-plane-directory/docker-compose.coolify.yml` | `directory-caddy` |
| Control Plane | `/server/control-plane/docker-compose.coolify.yml` | `caddy` |
| Community Node | `/server/community-node/docker-compose.coolify.yml` | `caddy` |

The installer window and the terminal installation use `docker-compose.yml` and its overlays, not these files;
the Caddyfiles are shared.

## 1. Memory

Both environments on one VPS need about 5 to 6 GB of memory while running (five Java services per environment),
An 8 GB VPS with 8 GB of swap is enough for the beta; for more
load, put development on a second VPS (**Servers → Add**). Each Java service is capped at 512 MB of heap
(`JAVA_TOOL_OPTIONS` in `server/Dockerfile.runtime`; set the variable on a service in Coolify to give it more).

To keep a redeployment short, every service except the databases and Redis stops within 3 seconds
(`stop_grace_period: 3s`), and health checks run every 2 seconds while a service starts (`start_interval: 2s`), so
each one counts as ready as soon as it is. A redeployment takes about a minute and a half, about 40 seconds of it
Coolify's own preparation.

## 2. Resources

Set up the project as in [Installing with Coolify](install-coolify.md), with these differences:

1. **Environments.** The project has `production`; add `develop`. Each gets its own three resources.
2. **Resource type.** **+ New → Private Repository (with GitHub App)**, repository `cbgm/Sparrow`. The GitHub App
   tells Coolify about pushes; a *Public Repository* resource gets no pushes and never deploys by itself.
3. **Branch** (resource → **Git Source** tab): in develop `development-directory`, `development-control-plane` or
   `development-community-node`; in production `production-directory`, `production-control-plane` or
   `production-community-node`. The development branches exist after the first push that changes that server,
   the production branches after the first tag; until then use `develop` and `master`.
4. Leave **Auto Deploy** on (**Advanced** tab). **Watch Paths** stay empty: the workflows move a server's branch
   only when that server changed, so every move is a real change.
5. **Domains.** Each environment needs its own names, for example:

    | | production | develop |
    |---|---|---|
    | Directory | `directory.203-0-113-10.sslip.io` | `dev-directory.203-0-113-10.sslip.io` |
    | Control Plane | `control.203-0-113-10.sslip.io` | `dev-control.203-0-113-10.sslip.io` |
    | Community Node | `node.203-0-113-10.sslip.io` | `dev-node.203-0-113-10.sslip.io` |

## 3. Environment variables

The same as in [Installing with Coolify](install-coolify.md#step-4-the-directory); in develop, the URLs point to the
develop servers (`CONTROL_PLANE_DIRECTORY_URL=https://dev-directory.…`, `CONTROL_PLANE_URL=https://dev-control.…`),
and the develop Directory, Control Plane and Community Node set `SPARROW_IMAGE_TAG=develop`. Production leaves it
unset (`production`).
Debug builds of the app use the develop Directory (`CONTROL_PLANE_DIRECTORY_URL` in `local.properties`), release
builds the production one (`CONTROL_PLANE_RELEASE_DIRECTORY_URL`). Every variable with its default:
[Installing the servers](installation.md#settings-of-each-server).

## 4. How a push reaches develop and a tag reaches production

A push to `develop` or a branch made from it (not `master`, `release/**`) runs `deploy-servers.yml`. It compares
the push with the branch's previous state (a new branch: with where it left `develop`). When the Control Plane or the
Community Node changed, it first builds the five Java server images and publishes them as
`ghcr.io/<owner>/sparrow-<service>:develop` (and `:develop-<commit>`), and for any changed server also the helper
images (Caddy, Python helpers, the Directory; `.github/scripts/publish-helper-images.sh`); then it force-moves the branch of every server
it really changes to the pushed commit, and Coolify deploys only those servers, pulling the new images. Tests,
documentation and app code do not count, nor a change to `gradle/libs.versions.toml` that only touches libraries, plugins or versions no server build uses (`.github/scripts/server-relevant-changes.py`, also used by `sparrow-server-bundle.yml` and the server checks in `pr-checks.yml`). **Actions → Deploy servers → Run workflow** on a branch moves all three
branches to it. What counts:

| Server | Changes that deploy it |
|---|---|
| Directory | `server/control-plane-directory/` |
| Control Plane | `server/node-registry/`, `server/presence-directory/`, `server/control-plane/`, `server/installer/app/` and the shared ones |
| Community Node | `server/mailbox/`, `server/federation/`, `server/gateway/`, `server/exchange-rates/`, `server/link-preview/`, `server/community-node/`, `server/installer/app/` and the shared ones |
| shared (Control Plane and Community Node) | `server/protocol/`, `server/security/`, `server/persistence/`, `server/observability/`, `server/Dockerfile`, `build-logic/`, `gradle/`, `gradle.properties`, `settings.gradle.kts` |

A `v*` tag runs `release.yml`; its job *Move the production branches of the changed servers* compares the tag with
the commit each `production-*` branch points to and force-moves only the branches of the servers it changes, by the
same table, with the workflow's own GitHub token. It runs after *Build server images and bundles*, first points the
image tag `production` to this release's Java images and publishes the helper images as `production`. Coolify's Auto Deploy sees those pushes and deploys only
those servers; a tag that changes no server (only the app, tests or documentation) deploys nothing. Pushes to
`master` or `release/x.y` never touch production. Never push to the `production-*` branches by hand except for a
rollback (section 5).

**Moving from the single `production` branch:** the first tag after the split compares with the old `production`
branch, moves the branches of changed servers and creates the others at the commit that already runs, so nothing is
rebuilt needlessly. Before that tag, switch the three production resources to their `production-*` branch (Git
Source tab); a resource whose branch does not exist yet deploys nothing until the tag created it. The old
`production` branch is no longer moved and can be deleted afterwards.

## 5. Rollback and backups

A production update is a new tag. To go back, set `SPARROW_IMAGE_TAG` on the affected production resource to the
previous release version (for example `v1.0.0-beta.1`) and redeploy; for a Compose or Caddy change also move its
branch back, for example `git push --force origin v1.0.0-beta.1^{commit}:refs/heads/production-community-node`.
A database migration of the newer version is not undone, so back up first. Remove the variable again with the
next release.

Back up the volumes before a production release (Coolify prefixes them with the resource UUID; `docker volume
ls` shows them): the Directory's `directory-state` (signing key, registrations) and `phone-verifier-state`,
the Control Plane's `registry-identity`, `registry-authority`, `node-registry-database-data`,
`presence-redis-data`, the node's `node-identity`, `mailbox-database-data`, `gateway-blob-data`. For one
volume:

```bash
docker run --rm -v <uuid>_directory-state:/data:ro -v /root/backups:/backup alpine \
  tar czf /backup/directory-state-$(date +%F).tar.gz -C /data .
```

The Directory signing key and the Control Plane's `registry-identity` cannot be recreated: apps pin the
Directory key, and the Directory and the nodes trust the Control Plane's identity.

## 6. What runs where

- **Directory:** `directory` holds the signing key and the registrations in `directory-state`; no other
  container mounts it. `phone-verifier` has its own two private keys in `phone-verifier-state` and publishes
  only its public keys in the shared `phone-public` volume, where `directory` certifies them. The
  administrator interface listens only inside the container: Coolify **Terminal** of `directory`, then
  `python /app/directory_admin_cli.py pending`. `directory-caddy` routes the public paths (the same as the
  installer's route).
- **Control Plane:** `registry-authority-init` creates the root identity once (volume `registry-identity`),
  derives the registry authority (volume `registry-authority`) and exits; `node-registry` mounts only the
  authority and its rotating signing keys, like the release installation. `directory-register` reads the root
  identity once per deployment to sign the registration proof. `directory-pin` keeps the pinned Directory key in
  the volume `directory-pin` for `presence-directory` and `directory-register`. `vouch-signer` reads the root
  identity (read-only) every day to sign the vouches of `CONTROL_PLANE_VOUCHES` and of `vouch add` (kept in
  `vouch-list.txt` in its volume) and writes them, with the plane's
  own address and key, to the volume `control-plane-vouches`, which Caddy serves; it makes no requests.
- **Community Node:** `mailbox`, `federation` and `gateway` run read-only with all capabilities dropped;
  `directory-sync` keeps the list of Control Planes from the Directory current. `directory-pin` pins the
  Directory key for it, as in the Control Plane, and `storage-init` hands the volumes to the services' user.

## 7. Moving an earlier Coolify test deployment

The first Coolify test setup used `docker-compose.yml` with built-in values. Change each resource's **Docker
Compose Location** to the `docker-compose.coolify.yml` above, set the URL variables ([Installing with Coolify](install-coolify.md#step-4-the-directory)) and the branch as
in section 2, and deploy in the order Directory, Control Plane, Community Node.
Nothing else is needed:

- **Directory:** Coolify names volumes after the resource (`<uuid>_directory-state`), so the same resource keeps
  its old volume, signing key and registrations.
- **Control Plane:** `registry-identity` is reused, so its identity stays.
- **Databases:** the old ones were created without a password and keep working; they are reachable only inside
  their stack. To give them the generated password, delete their volumes once (registrations, alias claims and
  mailboxes of test devices are lost).

## Troubleshooting

| Message | Cause |
|---|---|
| `Directory key not pinned` | the Directory was not reachable during the deployment; deploy again once it is |
| `Give the caddy service a domain` | no domain on the `caddy` service |
| `pull access denied` / `manifest unknown` for `ghcr.io/…` | the tag is not published yet (develop: run *Deploy servers* once; production: until the first release that publishes `production`, set `SPARROW_IMAGE_TAG` to the newest release version), or the GHCR packages are private (`docker login ghcr.io` on the VPS) |
| `connection reset by peer` while pulling from `ghcr.io` | the VPS's IPv6 route to GitHub drops; click **Redeploy**. If it keeps happening, let the VPS prefer IPv4: `echo 'precedence ::ffff:0:0/96 100' >> /etc/gai.conf && systemctl restart docker` (restarts all containers once) |
| `502 Bad Gateway` on the Directory | `directory-caddy` is not running or the domain sits on another service or port: the domain belongs on `directory-caddy` without a port; see its log and the log of `directory` |
| `Directory registration deferred` | the Control Plane's HTTPS is not reachable yet, or wrong Directory URL |
| A push deploys nothing in develop | no server file changed (intended), the run of *Deploy servers* failed, Auto Deploy is off, the resource does not track its `development-*` branch, or they are not connected through the GitHub App |
| A tag did not deploy production | the tag changed no server file (intended; the release run says "unchanged, not deployed"), the job *Move the production branches of the changed servers* failed, or the resource does not track its `production-*` branch |
| `Not a phone number with country code` | an entry in `PRESENCE_TEST_PHONE_NUMBERS` is not like `+16505550101` |
| `Sparrow phone verification: required, but FIREBASE_ADMIN_JSON is empty or not …` | paste the whole service account file with **Is Multiline?** ticked, or set `PHONE_VERIFICATION_REQUIRED=false` |
| `error mounting … not a directory` | an old Compose file with bind mounts; the Coolify files build their Caddyfiles into the image (`Dockerfile.coolify-caddy`) |
