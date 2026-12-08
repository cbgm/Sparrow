# Installing in the terminal

This guide installs a complete Sparrow network on **one Linux server without a desktop** (a VPS you reach over
SSH): the Control Plane and a Community Node, then the Directory, and finally the app is pointed at it. Follow the
steps in order; everything you need is on this page. Every step is a command you can copy.

!!! info "Other ways to install"
    A computer with a desktop: [Installing with the installer window](install-window.md). A VPS that runs
    Coolify: [Installing with Coolify](install-coolify.md). Use only one way per server.

The examples use Ubuntu 24.04 and the (fictional) public address `203.0.113.10`. Replace it with yours.

## Step 1: Prepare the server

1. **Size.** At least 4 GB of memory (8 GB recommended), 2 CPU cores, 20 GB of free disk plus the space for
   attachments (10 GiB by default).
2. **Log in:** `ssh root@203.0.113.10`.
3. **Firewall.** Allow SSH, HTTP and HTTPS, nothing else:

    ```bash
    ufw allow 22/tcp && ufw allow 80/tcp && ufw allow 443/tcp && ufw enable
    ```

    Nothing else on this server may use ports 80 or 443 (no other web server, no Coolify).

4. **Swap.** Many VPS images have none; without it services get killed when memory runs short. Add 8 GB:

    ```bash
    fallocate -l 8G /swapfile && chmod 600 /swapfile && mkswap /swapfile && swapon /swapfile
    echo '/swapfile none swap sw 0 0' >> /etc/fstab
    ```

5. **Docker, Python and Git:**

    ```bash
    curl -fsSL https://get.docker.com | sh
    apt install -y python3 python3-pip python3-cryptography git unzip
    ```

6. **Names.** Each server needs a name. The easiest is the free automatic names, which need no DNS:
   `control-203-0-113-10.sslip.io`, `node-203-0-113-10.sslip.io` and `directory-203-0-113-10.sslip.io`
   (they change when the IP address changes). With your own domain, create three DNS `A` records pointing to
   `203.0.113.10` instead, for example `control.example.com`, `node.example.com` and `directory.example.com`.
   HTTPS certificates are created automatically.

## Step 2: Set up Firebase for phone verification

Users verify their phone number once by SMS at sign-up, and the app always does this through Firebase, so
every network needs a Firebase project. Besides the app, only the Directory talks to Firebase: it checks the
result with the service account file (point 5). You can turn that check off in step 4; then the app still sends
the SMS, but numbers stay unverified and only the Control Plane's test numbers can be found by phone number (see
[Phone verification and test numbers](installation.md#phone-verification-and-test-numbers)). Do this in a
browser on your own computer.

1. **Project.** In the [Firebase console](https://console.firebase.google.com) create a project. Phone sign-in
   needs the **Blaze** (pay as you go) plan.
2. **Phone sign-in.** Authentication → Sign-in method → enable **Phone**.
3. **Android app.** Project settings → Add app → Android, package name `com.cbgm.sparrow`. Add the SHA-1 and
   SHA-256 fingerprints of every key the app is signed with (`keytool -list -v -keystore <keystore>`). No
   `google-services.json` is needed.
4. **Note the app values.** Project settings → your Android app: **App ID**, **Web API key** and **project ID**.
   You need them in step 7.
5. **Service account file.** Project settings → Service accounts → **Generate new private key**. Copy the JSON
   file to the server and protect it:

    ```bash
    scp firebase-admin.json root@203.0.113.10:/root/firebase-admin.json
    ssh root@203.0.113.10 chmod 600 /root/firebase-admin.json
    ```

    Never commit it or send it to anyone.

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
   and is refused by the SMS region policy. You enter the same numbers in step 3.

## Step 3: Install the Control Plane and the Community Node

1. Get the server bundle and unpack it into a **new, empty folder**. On the
   [GitHub releases](https://github.com/cbgm/Sparrow/releases) page, copy the link of the newest
   `sparrow-server-<version>-linux.zip` and use it here:

    ```bash
    mkdir ~/sparrow-server && cd ~/sparrow-server
    curl -fL -o sparrow-server.zip <link you copied>
    unzip sparrow-server.zip && rm sparrow-server.zip
    ```

    Never unpack it over an existing server.

2. Install with the automatic names (or, with your own names, replace `--auto-dns` by
   `--node-domain node.example.com --control-domain control.example.com`):

    ```bash
    ./Start-SparrowServer.sh install --component combined --mode public --auto-dns
    ./Start-SparrowServer.sh status --component combined
    ```

    The first installation downloads the server images and takes a few minutes.

3. Set the **operator name** and, if you want, the **test phone numbers**. Start the text menu with
   `./Start-SparrowServer.sh`, choose **5** (*Settings*) and the number in front of each line:
    - **Operator name:** a name for whoever runs this server, for example your name. Use the same name on all
      nodes you run, so the app never routes one message through two of your nodes.
    - **Test phone numbers:** the test numbers from step 2, comma-separated, for example
      `+16505550101,+16505550102`. Any device that enters one of these numbers takes it over, so never enter real users' numbers.

    Go back with `b`, choose **1** (*Start / apply settings*) to apply them, and quit the menu with `q`.

## Step 4: Install the Directory

The Directory is the signed list of Control Planes that every app trusts. Its installer is not part of the
release ZIP; it comes from the source code.

1. Get the source code and create a folder for the Directory:

    ```bash
    cd ~ && git clone https://github.com/cbgm/Sparrow.git
    python3 ~/Sparrow/server/control-plane-directory/Build-SparrowDirectoryInstaller.py --install ~/sparrow-directory
    cd ~/sparrow-directory
    ```

2. Install it. It shares the HTTPS proxy of the server from step 3, so do not add `--standalone`:

    ```bash
    ./Start-SparrowDirectory.sh install --server-folder ~/sparrow-server \
      --phone-verification --firebase-admin-file ~/firebase-admin.json \
      --phone-verifications-per-day 10 --phone-verification-resends 1
    ```

    - `--phone-verifications-per-day`: sign-ups per day for the whole network (`0` = no limit).
    - `--phone-verification-resends`: how often the app may send the code again.
    - To turn the check off, use `--no-phone-verification` instead of the three phone options.
    - With your own name add `--hostname directory.example.com`; otherwise it uses
      `directory-203-0-113-10.sslip.io`.

3. Check it and note the Directory URL:

    ```bash
    ./Start-SparrowDirectory.sh status
    ./Start-SparrowDirectory.sh detect
    ```

## Step 5: Connect the server to the Directory

Run the install command from step 3 again with the Directory URL. It keeps all data and only adds the
Directory:

```bash
cd ~/sparrow-server
./Start-SparrowServer.sh install --component combined --mode public --auto-dns \
  --directory-url https://directory-203-0-113-10.sslip.io
```

(With your own names: the same `--node-domain` and `--control-domain` as in step 3, and your Directory name.) The
Control Plane pins the Directory's key and registers itself there; the Community Node keeps the Directory's list
of Control Planes current. Check that the Control Plane is registered:

```bash
cd ~/sparrow-directory && ./Start-SparrowDirectory.sh planes
```

## Step 6: Check that everything works

```bash
curl -fsS https://directory-203-0-113-10.sslip.io/health
curl -fsS https://directory-203-0-113-10.sslip.io/v1/control-planes
curl -fsS https://control-203-0-113-10.sslip.io/health/registry
curl -fsS https://control-203-0-113-10.sslip.io/health/presence
curl -fsS https://control-203-0-113-10.sslip.io/v1/nodes
curl -fsS https://node-203-0-113-10.sslip.io/health/gateway
curl -fsS https://node-203-0-113-10.sslip.io/health/federation
curl -fsS https://node-203-0-113-10.sslip.io/health/mailbox
```

Every command must answer without an error; `/v1/control-planes` lists your Control Plane and `/v1/nodes` your
Community Node. If something fails: `./Start-SparrowServer.sh logs --component combined` in `~/sparrow-server`,
or `./Start-SparrowDirectory.sh logs` in `~/sparrow-directory`.

## Step 7: Build the app for your network

The app only needs the Directory URL and the Firebase values; it finds everything else through the Directory.
On your development computer, add to `local.properties` in the root of the source code (next to your SDK entry):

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

The scripts are in `server/backup` of the source code:

- **From a Windows PC:** double-click `server/backup/Setup-SparrowBackup.cmd`, paste the server's address and, if
  asked, enter the server's root password once. It installs the nightly backup on the server and copies it to your
  PC every day.
- **From Linux or macOS:** the three commands in `server/backup/README.md`.

Keep the copies private: they contain the Directory's signing key. Never delete these volumes to fix a problem.

**Restore:** stop the server, then `./restore-sparrow.sh <archive> <volume>` on it (details in
`server/backup/README.md`). A whole new server or a new domain for the Directory:
[Recovering the Directory](installation.md#recovering-the-directory).

## Step 9: Updates

```bash
cd ~/sparrow-server && ./Start-SparrowServer.sh update --release
cd ~/Sparrow && git pull && cd ~/sparrow-directory && ./Start-SparrowDirectory.sh update --source ~/Sparrow
```

Identities, databases and settings are kept.

## Vouching for another operator's Control Plane (optional)

If you know the operator of another Control Plane, you can vouch for it, so apps add it even while the Directory is
down: text menu → **Settings** → **Vouched Control Planes**, one entry `https://address=key` with the key from their `/v1/control-plane-identity`, then **Start /
apply settings**. Steps and rules: [Vouching for a Control Plane](installation.md#vouching-for-a-control-plane).

## More Community Nodes (optional)

- **On this server:**

    ```bash
    cd ~/sparrow-server
    ./Start-SparrowServer.sh nodes add --name "Node B" --mode public --node-domain node-b.example.com
    ./Start-SparrowServer.sh nodes install --id <id printed by add>
    ```

    Without `--control-plane-url` the node registers at this installation's Control Plane. Every node gets its own
    identity, database and volumes.

- **On another server, for this Control Plane:** prepare it as in step 1, unpack the release ZIP as in step 3, but
  do not install Combined. Add the node with your Control Plane's URL instead and give it the same operator name:

    ```bash
    ./Start-SparrowServer.sh nodes add --name "Node C" --mode public --auto-dns \
      --control-plane-url https://control-203-0-113-10.sslip.io
    ./Start-SparrowServer.sh nodes install --id <id printed by add>
    python3 app/node_operator.py --operator="Your name"
    ./Start-SparrowServer.sh nodes start --id <id printed by add>
    ```

All commands: `./Start-SparrowServer.sh --help`, `./Start-SparrowServer.sh nodes --help`,
`./Start-SparrowDirectory.sh --help`. Every setting with its default is listed in
[Installing the servers](installation.md#settings-of-each-server).
