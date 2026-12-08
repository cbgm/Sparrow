# Installing with the installer window

This guide installs a complete Sparrow network on **one computer** with the installer window: the Control Plane
and a Community Node, then the Directory, and finally the app is pointed at it. Follow the steps in order;
everything you need is on this page. The window runs on Windows, macOS and Linux with a desktop.

!!! info "Other ways to install"
    No desktop (a VPS over SSH): [Installing in the terminal](install-terminal.md). A VPS that runs Coolify:
    [Installing with Coolify](install-coolify.md). Use only one way per computer.

The examples use the (fictional) public address `203.0.113.10`. Replace it with yours.

## Step 1: Prepare the computer

1. **Memory and disk.** At least 4 GB of memory (8 GB recommended), 2 CPU cores, 20 GB of free disk plus the space
   for attachments (10 GiB by default).
2. **Public address.** The computer needs a public IPv4 address with TCP ports **80** and **443** reachable from the
   internet. At home: forward ports 80 and 443 of your router to this computer. Firewall: allow 80 and 443 (and
   22 if you use SSH), nothing else.
3. **Free ports.** Nothing else on this computer may use ports 80 or 443 (no other web server, no Coolify).
4. **Docker.** Windows and macOS: install and start [Docker Desktop](https://www.docker.com/products/docker-desktop/).
   Linux: install Docker Engine with Compose v2 and add your user to the `docker` group.
5. **Python.** Python 3.9 or newer. Windows: from [python.org](https://www.python.org), tick *Add python.exe to
   PATH*. Linux: also the Tk package, for example `sudo apt install python3 python3-tk`. Then install the
   package for signed Directory lookups: `python3 -m pip install cryptography` (Windows: `py -3 -m pip install cryptography`).
6. **Swap (Linux only).** Many Linux machines have no swap; without it services get killed when memory runs
   short. Add 8 GB:

    ```bash
    sudo fallocate -l 8G /swapfile && sudo chmod 600 /swapfile && sudo mkswap /swapfile && sudo swapon /swapfile
    echo '/swapfile none swap sw 0 0' | sudo tee -a /etc/fstab
    ```

7. **Names.** Each server needs a name. The easiest is the free automatic names, which need no DNS:
   `control-203-0-113-10.sslip.io`, `node-203-0-113-10.sslip.io` and `directory-203-0-113-10.sslip.io`
   (they change when your IP address changes). With your own domain, create three DNS `A` records pointing to
   your address instead, for example `control.example.com`, `node.example.com` and `directory.example.com`.
   HTTPS certificates are created automatically.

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
   You need them in step 7.
5. **Service account file.** Project settings → Service accounts → **Generate new private key**. Save the JSON
   file somewhere safe on this computer, for example `firebase-admin.json` in your home folder. Never commit it
   or send it to anyone.
6. **SMS regions.** Authentication → Settings → **SMS region policy**: allow the countries of your users. New
   projects allow none until you set one.
7. **Cost limit.** Google Cloud console → Billing → Budgets & alerts: set a budget. The first SMS each day are
   free, then the price depends on the country.
8. **API key.** While the app is not installed from the Play Store, do not restrict the Web API key to the
   Android app (Firebase checks SMS requests with reCAPTCHA on `<project-id>.firebaseapp.com`). Once the app
   comes from the Play Store, restrict the key and turn on App Check with Play Integrity.
9. **Test numbers (optional).** Authentication → Sign-in method → Phone → *Phone numbers for testing*: add
   numbers with a fixed code, for example `+16505550101` with code `123456`. You enter the same numbers in step 3.

## Step 3: Install the Control Plane and the Community Node

1. Download `sparrow-server-<version>-windows.zip` (Windows) or `sparrow-server-<version>-linux.zip` (Linux and
   macOS) from the [GitHub releases](https://github.com/cbgm/Sparrow/releases) and unpack it into a **new, empty
   folder**, for example `Sparrow Server` in your home folder. Never unpack it over an existing server.
2. Start the installer in that folder: double-click `Start-SparrowServer.cmd` (Windows) or
   `Start-SparrowServer.command` (macOS), or run `./Start-SparrowServer.sh` (Linux).
3. Under **What to install** choose **Combined** (Control Plane + Community Node).
4. Choose **Public**. Keep the **automatic hostnames** ticked for sslip.io names, or untick it and enter your
   own two names (`control.example.com`, `node.example.com`).
5. Leave **Directory Server URL** empty for now; the Directory is installed in the next step.
6. **Operator name:** a name for whoever runs this server, for example your name. Use the same name on all
   nodes you run, so the app never routes one message through two of your nodes.
7. **Test phone numbers** (optional): the test numbers from step 2, comma-separated, for example
   `+16505550101,+16505550102`. Any device that enters one of these numbers takes it over, so never enter real users' numbers.
8. Click **Install** and wait until the status shows the services as running. The first installation downloads
   the server images and takes a few minutes.

## Step 4: Install the Directory

The Directory is the signed list of Control Planes that every app trusts. Its installer is not part of the
release ZIP; it comes from the source code.

1. Install [Git](https://git-scm.com) and get the source code:

    ```bash
    git clone https://github.com/cbgm/Sparrow.git
    ```

2. Start the Directory installer in `Sparrow/server/control-plane-directory`: double-click
   `Start-SparrowDirectory.cmd` (Windows) or `Start-SparrowDirectory.command` (macOS), or run
   `./Start-SparrowDirectory.sh` (Linux).
3. It first asks for a folder for the Directory (default `Sparrow Directory` on the desktop). Click
   **Create and open**; the window opens again in that folder.
4. **Hostname:** keep *Automatic* (`directory-203-0-113-10.sslip.io`) or untick it and enter your own name
   (`directory.example.com`).
5. **HTTPS proxy:** choose **Sparrow Server's proxy (same IP)**. It is preselected because the server from step 3
   runs on this computer.
6. Tick **Verify phone numbers for all Control Planes**, choose the **Firebase Admin file** from step 2, and set
   **Verifications per day** (sign-ups per day for the whole network, default `10`; `0` = no limit) and
   **Resends** (how often the app may send the code again, default `1`). To turn the check off, untick the box (the Firebase Admin file is then not needed).
7. Click **Install / Start**.
8. Click **Copy** next to the **Directory URL**, for example `https://directory-203-0-113-10.sslip.io`.

## Step 5: Connect the server to the Directory

1. Go back to the server installer window from step 3.
2. Paste the Directory URL into **Directory Server URL**.
3. Click **Start / apply settings**. The Control Plane pins the Directory's key and registers itself there; the
   Community Node keeps the Directory's list of Control Planes current.

## Step 6: Check that everything works

Open these addresses in a browser (with your own names, if you use them):

1. `https://directory-203-0-113-10.sslip.io/health` answers, and
   `https://directory-203-0-113-10.sslip.io/v1/control-planes` lists your Control Plane.
2. `https://control-203-0-113-10.sslip.io/health/registry` and `/health/presence` answer.
3. `https://control-203-0-113-10.sslip.io/v1/nodes` lists your Community Node.
4. `https://node-203-0-113-10.sslip.io/health/gateway`, `/health/federation` and `/health/mailbox` answer.

The Control Plane and the Community Node also have an overview page at `/index` with these links. If something
fails, click **Status** and **Logs** in the installer window.

## Step 7: Build the app for your network

The app only needs the Directory URL and the Firebase values; it finds everything else through the Directory.
For a local build, add to `local.properties` in the root of the source code (next to your SDK entry):

```properties
CONTROL_PLANE_DIRECTORY_URL=https://directory-203-0-113-10.sslip.io
CONTROL_PLANE_RELEASE_DIRECTORY_URL=https://directory-203-0-113-10.sslip.io
FIREBASE_APP_ID=1:...:android:...
FIREBASE_API_KEY=AIza...
FIREBASE_PROJECT_ID=<project-id>
```

Build and install the app (see [First build](../getting-started/first-build.md)), sign up with a phone number or a
test number on two phones, and send a message. For release builds on GitHub Actions the same values are
repository variables (see [Release process](../development/release-process.md#repository-variables)).

## Step 8: Back up

Back up now and automatically every day. These cannot be recreated: the Directory's signing key and registrations,
the phone verifier's keys, the Control Plane's root identity and the Community Nodes' identities. Every app pins the
Directory's key: if it is lost, every app has to be pointed at a new Directory.

- **Server on Linux:** run `server/backup/backup-sparrow.sh` as root once and from cron every night
  (`17 3 * * * /root/backup-sparrow.sh`, see `server/backup/README.md`), and copy `/root/backups` to another
  computer regularly. From a Windows PC, `server/backup/Setup-SparrowBackup.cmd` sets up both by double-click.
- **Server on Windows or macOS:** copy each volume into a file, for example in PowerShell or Terminal:

    ```bash
    docker run --rm -v sparrow-central-directory-state:/data:ro -v "$HOME":/backup alpine \
      tar czf /backup/directory-state.tar.gz -C /data .
    ```

    Do the same for `sparrow-phone-verifier-state` and the `node-identity` and `registry-identity` volumes
    (`docker volume ls` lists them), back up the `control-plane/secrets` folder of the server folder, and keep the
    files on another disk.

Keep the copies private: they contain the Directory's signing key. Never delete these volumes to fix a problem.

**Restore:** stop the server, then `./restore-sparrow.sh <archive> <volume>` on it (details in
`server/backup/README.md`). A whole new server or a new domain for the Directory:
[Recovering the Directory](installation.md#recovering-the-directory).

## Step 9: Updates

- **Server:** in the server window, card **Updates** → **Update to latest release**. Identities, databases and
  settings are kept.
- **Directory:** in the Directory window, card **Updates** → **Update from source...**, after `git pull` in your
  source folder.

## Vouching for another operator's Control Plane (optional)

If you know the operator of another Control Plane, you can vouch for it, so apps add it even while the Directory is
down: card *Vouching for other Control Planes* in the server window, one entry `https://address=key` with the key from their `/v1/control-plane-identity`, then **Start /
apply settings**. Steps and rules: [Vouching for a Control Plane](installation.md#vouching-for-a-control-plane).

## More Community Nodes (optional)

- **On this computer:** server window → **Nodes...** → **Add...**: name, **Public**, hostname (automatic or
  your own), Control Plane URL empty (= this installation), then **Install**. Every node gets its own identity,
  database and volumes.
- **On another computer, for this Control Plane:** prepare that computer as in step 1, unpack the release ZIP as
  in step 3, choose **Community Node only** under **What to install**, then **Nodes...** → **Add...** with your
  Control Plane URL (`https://control-203-0-113-10.sslip.io`) and the same operator name.

Every setting with its default is listed in [Installing the servers](installation.md#settings-of-each-server).
