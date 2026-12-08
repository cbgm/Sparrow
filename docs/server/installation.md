# Installing the servers

A Sparrow network has three kinds of servers. Pick one of the three ways to install below and follow that guide
from top to bottom: each guide is complete on its own, from preparing the machine and Firebase to building the
app, backups and updates.

| Way | For | Guide |
|---|---|---|
| **Installer window** | a computer with a desktop (Windows, macOS, Linux), also at home behind a router | [Installing with the installer window](install-window.md) |
| **Terminal** | a Linux VPS reached over SSH, no desktop | [Installing in the terminal](install-terminal.md) |
| **Coolify** | a VPS that runs [Coolify](https://coolify.io), which builds and deploys the servers from the repository | [Installing with Coolify](install-coolify.md) |

All three run the same server code and the same HTTPS routes; they differ only in who starts the containers and
who owns HTTPS. Use only one way per machine: the installer and Coolify both need ports 80 and 443.

## The servers and how they trust each other

| Server | What it does | How many |
|---|---|---|
| **Directory** | Signed list of the Control Planes; phone verification for all of them. Run by the network's operator. | one for the whole network |
| **Control Plane** | Node registry (signed node directory) and presence directory (alias claims, invitation routes). | one or more |
| **Community Node** | Mailboxes, circuit relay (gateway), federation, encrypted attachment blobs, exchange rates and link previews. | one or more, ideally run by different people |

- The **Directory** creates its signing key once. Apps and servers pin that key on first contact; it can never
  change without every app noticing, so it must be backed up.
- A **Control Plane** pins the Directory key, registers itself at the Directory (after the Directory checked its
  HTTPS endpoint and key) and creates its own root identity once.
- A **Community Node** registers at a Control Plane, which publishes it in the signed node directory.
- The **app** is built with the Directory URL; everything else it finds through the Directory. Every network
  therefore needs a Directory, also a closed one (for example a company's): a Control Plane alone is not enough.

## If the Directory is down

The Directory is needed to join the network, not to use it. While it is unreachable:

**Keeps working**

- **Existing apps.** Each app stores the Directory's last signed list of Control Planes and keeps using it, also
  after its validity has run out. Messages, groups, attachments and invitations go only through Control Planes and
  Community Nodes.
- **Control Planes and Community Nodes.** They are registered already and keep their last list. A Control Plane
  checks phone attestations with the Directory key it pinned, without asking the Directory.
- **Bound phone numbers.** A number stays on its device; every registration of the app renews the binding.

**Stops**

- **Sign-up and restoring an identity:** both need the phone verifier, which runs at the Directory.
- **Fresh installs:** a new device has no stored list and finds no Control Plane.
- **Moving a number to a new device** (new phone, reinstall): that needs a new attestation.
- **New Control Planes** cannot register at the Directory. Apps still add one when two Control Planes they trust
  vouch for it (see [Vouching for a Control Plane](#vouching-for-a-control-plane)).
- **Changes to the list** (a Control Plane moved or removed) do not reach the apps.

Control Planes never discover each other on their own. Community Nodes advertise their Control Planes at
`/v1/control-planes`, but an app with a Directory URL ignores these hints, so a node cannot slip an untrusted
Control Plane into it. Only the Directory's signed list and vouches of trusted Control Planes add a Control Plane;
only the Directory can revoke one.

When the Directory is back, everything continues by itself, as long as it still has its signing key. With a lost
key every app has to be pointed at a new Directory, which is why its state is the most important backup.

## Vouching for a Control Plane

Operators of Control Planes can vouch for each other's Control Planes. An app adds a Control Plane that is not in the
Directory's list once **two different Control Planes it already trusts** vouch for it; that Control Plane can then
vouch for others. So the network can bring in new Control Planes and replace lost ones while the Directory is
unreachable, without anyone having to trust a Community Node or an unknown server.

1. **The new Control Plane's operator** opens `https://<their-control-plane>/v1/control-plane-identity` (also linked
   as *Identity* on the Control Plane's `/index` page) and sends the `baseUrl` and the `publicKey` to the operators of
   two existing Control Planes, for example by mail or chat. The page exists on a Public installation once the
   Control Plane runs this version.
2. **Each of these operators checks with them that the key is right** (read the first characters aloud on the phone,
   like a safety number), then adds it on their own Control Plane. The change takes effect at once, without a
   redeployment:

    - **Coolify:** open the Control Plane resource → **Terminal** → container `vouch-signer`, and run

        ```
        vouch add https://control-b.example.com=MCowBQYDK2VwAyEA...
        ```

    - **Installer:** in a terminal on the server,
      `docker exec sparrow-vouch-signer-vouch-signer-1 vouch add https://control-b.example.com=MCow...`. The installer
      window (card *Vouching for other Control Planes*) and the text menu (**Settings** → **Vouched Control Planes**)
      keep a list too, applied with **Start / apply settings**.

    `vouch list` shows what this Control Plane vouches for, `vouch remove https://control-b.example.com` stops
    vouching. On Coolify the list can also be set as the variable `CONTROL_PLANE_VOUCHES` (one `https://address=key`
    per line), which needs a redeployment; both lists count. Vouching needs a Public installation: the installer
    starts the signer (`public-proxy/vouch-signer.compose.yml`) only there.

3. The Control Plane signs the vouch with its root identity and publishes it at `/v1/control-plane-vouches`; the
   vouch signer renews it every day, and each vouch is valid for 30 days. Apps ask their trusted Control Planes for
   vouches at most once an hour and show the added Control Plane in Settings → Network as *Vouched for by trusted
   Control Planes*.
4. **To stop vouching**, run `vouch remove` (or remove the entry from the setting). Apps drop the Control Plane once
   fewer than two valid vouches are left, at the latest 30 days later.

The rules apps follow:

- The two vouches must come from two different trusted Control Planes. Vouch only for Control Planes whose operator
  you know, and only from one of your Control Planes: two vouches from planes of the same operator are worth no more
  than one in practice.
- The Directory stays in charge. A Control Plane it revoked is never added, and an address in its list always keeps
  the Directory's Control Plane.

## Recovering the Directory

The Directory can always be recovered from its backup (`directory-state` and `phone-verifier-state`, see
`server/backup/README.md`):

1. **Install the Directory on the new server** with the guide you used (window, terminal or Coolify), and stop it
   right after the first start.
2. **Restore both archives** into its volumes with `server/backup/restore-sparrow.sh --replace <archive> <volume>`
   (installer: `sparrow-central-directory-state`, `sparrow-phone-verifier-state`; Coolify: `<uuid>_directory-state`,
   `<uuid>_phone-verifier-state`).
3. **Start it.** It has the old signing key and registrations again.
4. **Address:**
    - **Same domain:** point the domain's DNS record to the new server. Apps and servers continue on their own.
    - **New domain:** set the new Directory URL on every Control Plane and Community Node (installer: **Directory
      Server URL**; Coolify: `CONTROL_PLANE_DIRECTORY_URL`) and in the app build. Users of existing apps enter it in
      Settings → Network; the app accepts it because the key is the same.

Practise this once on a test server (steps: *Practise a restore* in `server/backup/README.md`). Without a backup of the signing key there is no recovery: every app then has to
be built for, or pointed at, a new Directory with a new key.

## Phone verification and test numbers

At sign-up the app always verifies the phone number with Firebase; there is no way to skip it. What the number
counts for depends on the Directory and the Control Plane:

| Directory | Number | Result |
|---|---|---|
| phone verification **on** (default) | any number | Firebase sends an SMS, the Directory's phone verifier issues a signed attestation, and the Control Plane binds the number to this device. A later device with an attestation for the same number takes it over |
| phone verification **on** | a Firebase test number (console: Authentication → Sign-in method → Phone → *Phone numbers for testing*) | no SMS, the fixed code is accepted, then the same as above. This is how testers reinstall without SMS |
| phone verification **off** (`PHONE_VERIFICATION_REQUIRED=false`, or the box unticked in the Directory installer) | any number | the app still sends the SMS through Firebase, but gets no attestation: the number stays unverified and nobody can find this user by phone number. Contacts are added by invitation or QR code |
| phone verification **off** | a number in the Control Plane's test list (`PRESENCE_TEST_PHONE_NUMBERS` / **Test phone numbers**) | the Control Plane treats it as proven without attestation, so it can be found. Any device that enters it takes it over |

Test numbers must exist in form but be fictional, for example `+1 650-555-0101` (US numbers 555-0100 to
555-0199) or a German number: a number like `+1 555-000-0001` belongs to no country, and Firebase's SMS region
policy refuses it. Never put real users' numbers into the Control Plane's test list.

More about each server: [Server overview](overview.md), [Control Plane](control-plane.md),
[Community Node](community-node.md).

## Settings of each server

This is the reference for every setting; the guides above tell you which ones to set. In the installer most
settings are fields in the window and the rest are written to the server folder
(`control-plane/.env.runtime`, `community-node/.env.runtime`, `sparrow.conf`); change those only through the
installer and apply them with **Start / apply settings**. On Coolify they are the resource's **Environment
Variables**. Passwords are always generated (installer: `secrets/`; Coolify: `SERVICE_PASSWORD_*`); never set them
by hand.

### Directory

| Setting | Default | Installer | Meaning |
|---|---|---|---|
| Hostname | `directory-<ip>.sslip.io` | **Hostname** (*Automatic*) / `--hostname` | public name of the Directory; Coolify: the domain on `directory-caddy` |
| HTTPS proxy | shared if a Sparrow server runs here | **HTTPS proxy** / `--standalone`, `--server-folder` | share the Caddy of a Sparrow server on the same machine, or run an own Caddy on 80/443 |
| `PHONE_VERIFICATION_REQUIRED` | `true` | **Verify phone numbers for all Control Planes** / `--phone-verification`, `--no-phone-verification` | phone verification on; with `true` and no valid Firebase file the phone verifier stops (unhealthy) |
| `FIREBASE_ADMIN_JSON` | – | **Firebase Admin file** / `--firebase-admin-file <file>` | Firebase Admin service account JSON of the app's Firebase project; only the phone verifier receives it, kept in memory (Coolify) or mounted read-only from `private/firebase-admin.json` (installer) |
| `PHONE_VERIFICATIONS_PER_DAY` | `10` | **Verifications per day** / `--phone-verifications-per-day N` | sign-ups per UTC day for the whole network; `0` = no limit. A full day sends no SMS |
| `PHONE_VERIFICATION_RESENDS` | `1` | **Resends** / `--phone-verification-resends N` | how often the app may send the code again per sign-up |

The Directory publishes its URL and public key in the window (**Copy**) and at `/.well-known/sparrow-directory`.
Its administrator interface listens only inside the container and is never published.

### Control Plane

| Setting | Default | Installer | Meaning |
|---|---|---|---|
| Hostname | `control-<ip>.sslip.io` | **automatic hostnames** / `--auto-dns`, `--control-domain` | public name; Coolify: the domain on `caddy` (`SERVICE_FQDN_CADDY`) |
| `CONTROL_PLANE_DIRECTORY_URL` | – | **Directory Server URL** / `--directory-url` (saved in `sparrow.conf`) | the Directory this Control Plane registers at and whose key it pins |
| `CONTROL_PLANE_DIRECTORY_PUBLIC_KEY` | pinned on first use (Coolify) | `sparrow.conf`, or built into the bundle | the Directory's public key (unpadded base64url). Coolify pins it on first use only if the Directory's signed list verifies with it; set it only to pin a known key. Never take it from the Directory you want to verify by hand |
| `PRESENCE_TEST_PHONE_NUMBERS` (Coolify) / `PRESENCE_TEST_PHONE_ALIASES` (installer) | – | **Test phone numbers** | test numbers with country code, comma-separated (`+16505550101,+16505550102`). The Control Plane treats them as proven without a phone attestation: any device that registers such a number holds it, the last one wins. Only their phone aliases are stored. Never enter real users' numbers. Not needed for testing with phone verification on (use Firebase test numbers); see [Phone verification and test numbers](#phone-verification-and-test-numbers) |
| `CONTROL_PLANE_VOUCHES` | – | **Vouched Control Planes** (`control-plane/sparrow.conf`) | Control Planes this one vouches for, one `https://address=publicKey` per line (see [Vouching for a Control Plane](#vouching-for-a-control-plane)) |
| `NODE_REGISTRY_REGISTRATION_RATE_LIMIT_REQUESTS` / `…_WINDOW_MILLISECONDS` | `30` per `3600000` (1 h) | `.env.runtime` | node registrations per client and window |
| `NODE_REGISTRY_HEARTBEAT_RATE_LIMIT_REQUESTS` / `…_WINDOW_MILLISECONDS` | `180` per `60000` (1 min) | `.env.runtime` | node heartbeats per client and window |
| `NODE_REGISTRY_HEARTBEAT_GRACE_MILLISECONDS` | `5000` (compose) | `.env.runtime` | how late a node's heartbeat may be before it drops out of the node directory |
| `NODE_REGISTRY_RATE_LIMIT_MAXIMUM_TRACKED_CLIENTS` | `100000` | `.env.runtime` | memory bound of the rate limiter |

### Community Node

| Setting | Default | Installer | Meaning |
|---|---|---|---|
| Hostname | `node-<ip>.sslip.io` | **automatic hostnames** / `--auto-dns`, `--node-domain` | public name; Coolify: the domain on `caddy` |
| `CONTROL_PLANE_URL` | the Combined Control Plane | **Control Plane URL** (Nodes… → Add) / `--control-plane-url` | the Control Plane this node registers at. Required on Coolify and for **Community Node only** |
| `CONTROL_PLANE_DIRECTORY_URL` | – | **Directory Server URL** / `nodes configure-directory --directory-url` | the Directory whose Control Plane list the node keeps current (`directory-sync`); empty = only `CONTROL_PLANE_URL` |
| `CONTROL_PLANE_DIRECTORY_PUBLIC_KEY` | pinned on first use (Coolify) | `--directory-public-key` | as for the Control Plane |
| `NODE_OPERATOR` | – (the node is its own operator) | **Operator name** | who runs the node, signed into its descriptor. Use the same name on all your nodes: apps never put two nodes of one operator into a circuit |
| `MAILBOX_MAXIMUM_MAILBOXES` | `100000` | `.env.runtime` | mailboxes this node holds at most |
| `MAILBOX_CREATION_WORK_BITS` | `18` | `.env.runtime` | proof of work an app must do to create a mailbox |
| `BLOB_MAXIMUM_BYTES` | `134217728` (128 MiB) | `.env.runtime` | largest encrypted attachment |
| `BLOB_MAXIMUM_STORAGE_BYTES` | `10737418240` (10 GiB) | `.env.runtime` | all attachments together; plan the disk for it |
| `EXCHANGE_RATES_URL` | Frankfurter (`https://api.frankfurter.dev/v2/rates?base=EUR`) | `.env.runtime` | where the node fetches exchange rates for group expenses once a day; the provider sees only the node's address |
| `RELAY_PRIVATE_DESTINATIONS` | `false` (LAN mode: `true`) | set by the mode | lets relays reach private addresses; only for LAN installations |

**Set by the installer, never by hand:** `CLIENT_ENDPOINT`, `MAILBOX_ENDPOINT`, `CONTROL_PLANE_URLS`,
`ADVERTISED_CONTROL_PLANE_URLS`, `MANUAL_CONTROL_PLANE_URLS`, `LOCAL_CONTROL_PLANE_DOMAIN`, the
`*_PROJECT_NAME`, `*_BIND_ADDRESS`, `*_HTTP_PORT`, `*_SITE_ADDRESS`, `*_DIAGNOSTIC_PORT` and database/Redis ports,
`COMMUNITY_NODE_DIRECTORY_CACHE_VOLUME`, and all `*_PASSWORD` / `*_PASSWORD_FILE` values. On Coolify the Compose
files derive them from the domain.

### All Java services

`JAVA_TOOL_OPTIONS` (default `-Xmx512m -XX:MaxMetaspaceSize=192m -XX:+UseSerialGC`, from `server/Dockerfile`)
caps each service's memory. Set it on a single service (Coolify: that service's variables) to give it more.

`SPARROW_IMAGE_PREFIX` / `SPARROW_IMAGE_TAG` (Coolify, all three servers; default `ghcr.io/cbgm/sparrow` /
`production`) choose the published images; the installer keeps the same values in `sparrow.conf` (**Images** in the settings).
Changing any variable needs only a **Redeploy**, which pulls the images and builds nothing.

More on Firebase costs and limits: `server/control-plane-directory/README-INSTALL.md` ("Phone verification",
"Firebase costs"). See also [Docker & Troubleshooting](operations.md) and [Secrets](secrets.md).
