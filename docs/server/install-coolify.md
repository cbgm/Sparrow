# Installing with Coolify

This guide installs a complete Sparrow network on **one VPS with [Coolify](https://coolify.io)**: the Directory,
the Control Plane and a Community Node, each as one Coolify resource, and finally the app is pointed at it.
Coolify runs the servers from the Sparrow repository, with the server images Sparrow publishes, and its proxy
provides HTTPS. Follow the steps in order;
everything you need is on this page.

!!! info "Other ways to install"
    A computer with a desktop: [Installing with the installer window](install-window.md). A VPS without
    Coolify: [Installing in the terminal](install-terminal.md). Use only one way per server.

The examples use a VPS with Ubuntu 24.04 and the (fictional) public address `203.0.113.10`. Replace it with yours.

## Step 1: Prepare the VPS and install Coolify

1. **Size.** At least 4 GB of memory (8 GB recommended), 2 CPU cores, 40 GB of disk plus the space for
   attachments (10 GiB by default).
2. **Log in:** `ssh root@203.0.113.10`.
3. **Swap.** Many VPS images have none; without it the kernel kills services (and Coolify itself) when a build
   and the running services need more memory than the VPS has. Add 8 GB:

    ```bash
    fallocate -l 8G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
    echo '/swapfile none swap sw 0 0' >> /etc/fstab
    ```

4. **Install Coolify:**

    ```bash
    curl -fsSL https://cdn.coollabs.io/coolify/install.sh | sudo bash
    ```

5. Open `http://203.0.113.10:8000`, create the admin account and choose **This Machine** as server.
6. **Firewall.** Allow 22, 80 and 443 (`ufw allow 22/tcp && ufw allow 80/tcp && ufw allow 443/tcp && ufw enable`).
   Port 8000 is needed only until Coolify has its own domain (**Settings → General → Domain**, for example
   `https://coolify.example.com`); then close it.
7. **Names.** Each server needs a name pointing to the VPS. The easiest is the free sslip.io names, which need no
   DNS: `directory.203-0-113-10.sslip.io`, `control.203-0-113-10.sslip.io` and `node.203-0-113-10.sslip.io`.
   With your own domain, create three DNS `A` records pointing to `203.0.113.10` instead, for example
   `directory.example.com`, `control.example.com` and `node.example.com`. HTTPS certificates are created
   automatically.

## Step 2: Set up Firebase for phone verification

Users verify their phone number once by SMS at sign-up, and the app always does this through Firebase, so
every network needs a Firebase project. Besides the app, only the Directory talks to Firebase: it checks the
result with the service account file (point 5). You can turn that check off in step 4; then the app still sends
the SMS, but numbers stay unverified and only the Control Plane's test numbers can be found by phone number (see
[Phone verification and test numbers](installation.md#phone-verification-and-test-numbers)).

1. **Project.** In the [Firebase console](https://console.firebase.google.com) create a project. Phone sign-in
   needs the **Blaze** (pay as you go) plan.
2. **Phone sign-in.** Authentication → Sign-in method → enable **Phone**.
3. **Android app.** Project settings → Add app → Android, package name `com.cbgm.sparrow`. Add the SHA-1 and
   SHA-256 fingerprints of every key the app is signed with (`keytool -list -v -keystore <keystore>`). No
   `google-services.json` is needed.
4. **Note the app values.** Project settings → your Android app: **App ID**, **Web API key** and **project ID**.
   You need them in step 8.
5. **Service account file.** Project settings → Service accounts → **Generate new private key**. Keep the JSON
   file safe; you paste its content in step 4. Never commit it or send it to anyone.
6. **SMS regions.** Authentication → Settings → **SMS region policy**: allow the countries of your users. New
   projects allow none until you set one.
7. **Cost limit.** Google Cloud console → Billing → Budgets & alerts: set a budget. The first SMS each day are
   free, then the price depends on the country.
8. **API key.** While the app is not installed from the Play Store, do not restrict the Web API key to the
   Android app (Firebase checks SMS requests with reCAPTCHA on `<project-id>.firebaseapp.com`). Once the app
   comes from the Play Store, restrict the key and turn on App Check with Play Integrity.
9. **Test numbers (optional).** Authentication → Sign-in method → Phone → *Phone numbers for testing*: add
   numbers with a fixed code. Use numbers that exist in form but are fictional, for example `+1 650-555-0101`
   (US numbers 555-0100 to 555-0199) or a German number; a number like `+1 555-000-0001` belongs to no country
   and is refused by the SMS region policy. You enter the same numbers in step 5.

## Step 3: Create the project

1. **Projects → Add**, name `Sparrow`. It comes with the environment `production`; use it.
2. In that environment you create three resources in steps 4 to 6, all the same way: **+ New → Public
   Repository**, repository `https://github.com/cbgm/Sparrow`, branch `master`, **Build Pack: Docker Compose**,
   **Base Directory** `/`, and the **Docker Compose Location** given in each step.

Coolify pulls every image Sparrow publishes (`ghcr.io/cbgm/sparrow-<name>:production`, the newest release: the Java
servers, Caddy with its routes and the small Python helpers) and builds nothing. A deployment takes about a minute
and a half, and so does a **Redeploy** after you changed a variable. `SPARROW_IMAGE_TAG` picks another published tag, for example a release version
(`v1.0.0-beta.3`); until the first release that publishes the `production` tag exists, set it to the newest release
version. Passwords (`SERVICE_PASSWORD_*`) are generated by Coolify once and kept; never enter them.

## Step 4: The Directory

1. **+ New → Public Repository** as in step 3, **Docker Compose Location**
   `/server/control-plane-directory/docker-compose.coolify.yml`.
2. **Domains** (General tab): enter `https://directory.203-0-113-10.sslip.io` on the service **`directory-caddy`**
   and nothing on the other services.
3. **Environment Variables** tab:

    | Variable | Value |
    |---|---|
    | `FIREBASE_ADMIN_JSON` | the whole content of the Firebase service account file from step 2. Paste it in the normal view, tick **Is Multiline?** and **Lock** (Coolify never shows it again) |
    | `PHONE_VERIFICATIONS_PER_DAY` | sign-ups per day for the whole network, default `10`; `0` = no limit |
    | `PHONE_VERIFICATION_RESENDS` | how often the app may send the code again, default `1` |
    | `PHONE_VERIFICATION_REQUIRED` | leave `true`. `false` turns the check off (then `FIREBASE_ADMIN_JSON` is ignored; see [Phone verification and test numbers](installation.md#phone-verification-and-test-numbers)) |

4. **Deploy.** When it is running, open `https://directory.203-0-113-10.sslip.io/health`; it must answer.

## Step 5: The Control Plane

1. **+ New → Public Repository** as in step 3, **Docker Compose Location**
   `/server/control-plane/docker-compose.coolify.yml`.
2. **Domains:** `https://control.203-0-113-10.sslip.io` on the service **`caddy`**, nothing on the others.
3. **Environment Variables:**

    | Variable | Value |
    |---|---|
    | `CONTROL_PLANE_DIRECTORY_URL` | `https://directory.203-0-113-10.sslip.io` |
    | `CONTROL_PLANE_DIRECTORY_PUBLIC_KEY` | leave empty: the key is pinned on the first deployment |
    | `PRESENCE_TEST_PHONE_NUMBERS` | optional: the test numbers from step 2, comma-separated, for example `+16505550101,+16505550102`. Any device that enters one of these numbers takes it over, so never enter real users' numbers |
    | `CONTROL_PLANE_VOUCHES` | optional: Control Planes of other operators you vouch for, one `https://address=publicKey` per line. Easier without a redeployment: `vouch add` in the Terminal of the `vouch-signer` container; see [Vouching for a Control Plane](installation.md#vouching-for-a-control-plane) |

4. **Deploy.** The Control Plane pins the Directory's key (only if the Directory's signed list verifies with it)
   and registers itself at the Directory; this can take up to five minutes while HTTPS starts. Then
   `https://directory.203-0-113-10.sslip.io/v1/control-planes` lists it.

## Step 6: The Community Node

1. **+ New → Public Repository** as in step 3, **Docker Compose Location**
   `/server/community-node/docker-compose.coolify.yml`.
2. **Domains:** `https://node.203-0-113-10.sslip.io` on the service **`caddy`**, nothing on the others.
3. **Environment Variables:**

    | Variable | Value |
    |---|---|
    | `CONTROL_PLANE_URL` | `https://control.203-0-113-10.sslip.io` |
    | `CONTROL_PLANE_DIRECTORY_URL` | `https://directory.203-0-113-10.sslip.io` |
    | `CONTROL_PLANE_DIRECTORY_PUBLIC_KEY` | leave empty |
    | `NODE_OPERATOR` | a name for whoever runs this node, for example your name. Use the same name on all nodes you run, so the app never routes one message through two of your nodes |

4. **Deploy.**

## Step 7: Check that everything works

Open these addresses in a browser:

1. `https://directory.203-0-113-10.sslip.io/health` answers, and `/v1/control-planes` lists your Control Plane.
2. `https://control.203-0-113-10.sslip.io/health/registry` and `/health/presence` answer.
3. `https://control.203-0-113-10.sslip.io/v1/nodes` lists your Community Node.
4. `https://node.203-0-113-10.sslip.io/health/gateway`, `/health/federation` and `/health/mailbox` answer.

The Control Plane and the Community Node also have an overview page at `/index`. If something fails, open the
resource in Coolify and read the **Logs** of its services; common messages are listed under
[Troubleshooting](#troubleshooting).

## Step 8: Build the app for your network

The app only needs the Directory URL and the Firebase values; it finds everything else through the Directory.
On your development computer, add to `local.properties` in the root of the source code (next to your SDK entry):

```properties
CONTROL_PLANE_DIRECTORY_URL=https://directory.203-0-113-10.sslip.io
CONTROL_PLANE_RELEASE_DIRECTORY_URL=https://directory.203-0-113-10.sslip.io
FIREBASE_APP_ID=1:...:android:...
FIREBASE_API_KEY=AIza...
FIREBASE_PROJECT_ID=<project-id>
```

Build and install the app (see [First build](../getting-started/first-build.md)), sign up with a phone number or a
test number on two phones, and send a message. For release builds on GitHub Actions the same values are
repository variables (see [Release process](../development/release-process.md#repository-variables)).

## Step 9: Back up

Back up now and automatically every day. These cannot be recreated: the Directory's signing key and registrations,
the phone verifier's keys, the Control Plane's root identity and the Community Nodes' identities. Every app pins the
Directory's key: if it is lost, every app has to be pointed at a new Directory.

The scripts are in `server/backup` of the source code:

- **From a Windows PC:** double-click `server/backup/Setup-SparrowBackup.cmd`, paste the server's address and, if
  asked, enter the server's root password once. It installs the nightly backup on the server and copies it to your
  PC every day.
- **From Linux or macOS:** the three commands in `server/backup/README.md`.

Keep the copies private: they contain the Directory's signing key. Never delete these volumes to fix a problem.

**Restore:** stop the server, then `./restore-sparrow.sh <archive> <volume>` on it (details in
`server/backup/README.md`). A whole new server or a new domain for the Directory:
[Recovering the Directory](installation.md#recovering-the-directory).

## Step 10: Updates

Open each resource and click **Redeploy**: Coolify pulls the images of the newest release (`production`) and the
newest `master`. Identities, databases and settings
are kept. Update the Directory first, then the Control Plane, then the Community Node.

## More Community Nodes (optional)

On another VPS (its own Coolify, or the [terminal installer](install-terminal.md#more-community-nodes-optional)),
repeat step 6 with that VPS's name and the same `CONTROL_PLANE_URL`, `CONTROL_PLANE_DIRECTORY_URL` and
`NODE_OPERATOR`. Every node needs its own name and VPS.

## Troubleshooting

| Message | Cause |
|---|---|
| `Directory key not pinned` | the Directory was not reachable during the deployment; deploy again once it is |
| `Give the caddy service a domain` | no domain on the `caddy` service |
| `pull access denied` / `manifest unknown` for `ghcr.io/…` | the image tag does not exist yet (set `SPARROW_IMAGE_TAG` to a published release version), or the GHCR packages are private (`docker login ghcr.io` on the VPS) |
| `connection reset by peer` while pulling from `ghcr.io` | the VPS's IPv6 route to GitHub drops; click **Redeploy**. If it keeps happening, let the VPS prefer IPv4: `echo 'precedence ::ffff:0:0/96 100' >> /etc/gai.conf && systemctl restart docker` (restarts all containers once) |
| `502 Bad Gateway` on the Directory | the domain sits on another service than `directory-caddy` or has a port; see the logs of `directory-caddy` and `directory` |
| `Directory registration deferred` | the Control Plane's HTTPS is not reachable yet, or the Directory URL is wrong |
| `Not a phone number with country code` | an entry in `PRESENCE_TEST_PHONE_NUMBERS` is not like `+16505550101` |
| `Sparrow phone verification: required, but FIREBASE_ADMIN_JSON is empty or not …` | paste the whole service account file with **Is Multiline?** ticked, or set `PHONE_VERIFICATION_REQUIRED=false` |

Every setting with its default is listed in [Installing the servers](installation.md#settings-of-each-server). To
run a second environment that deploys automatically on every push, like the Sparrow project does, see
[Coolify environments and automatic deployment](coolify-deployment.md).
