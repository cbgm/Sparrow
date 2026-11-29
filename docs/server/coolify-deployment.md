# Sparrow – Complete Server Deployment Documentation

> **Production & Self-Hosting Guide · Coolify Web UI · Terminal SSH & Docker Compose · Built-in Launcher Scripts · 29 November 2026**

This document describes how to deploy the Sparrow server infrastructure across three deployment methods:
1. **Coolify Web UI Deployment** (Cloud / Managed PaaS)
2. **Terminal SSH & Docker Compose Deployment** (Manual Linux CLI)
3. **Built-in Sparrow Launcher & Bootstrap Scripts** (Native Script / GUI Tooling)

---

## 1. System Architecture & Topology

Sparrow splits server operations into two distinct packages:
- **Control Plane & Directory (VPS 1):** Manages node registration, signed directory attestations, and phone alias presence.
- **Community Node (VPS 2):** Handles live onion relay circuits, recipient mailboxes, offline packet queues, and encrypted blob attachment storage.

### Public Domain & IP Mapping (Documentation Example)
The documentation uses example public IP `203.0.113.195` with wildcard DNS via `sslip.io`.

| Component | Host / Domain | Public HTTPS Endpoint | Purpose |
| :--- | :--- | :--- | :--- |
| **Control Plane** | `control-203-0-113-195.sslip.io` | `https://control-203-0-113-195.sslip.io` | Node registration & presence API |
| **Directory** | `directory-203-0-113-195.sslip.io` | `https://directory-203-0-113-195.sslip.io` | Directory signing & verification |
| **Community Node** | `node-203-0-113-195.sslip.io` | `https://node-203-0-113-195.sslip.io` | Gateway circuits, mailboxes, blobs |

---

## 2. Repository Structure & Configuration Source

- **Git Repository:** `cbgm/Sparrow`
- **Active Branch:** `feature/add_config_coolify` (or `master` / `main`)

### Key Server Files
```text
server/
├── Dockerfile
├── docker-compose.yml
├── control-plane/
│   ├── bootstrap-control-plane.sh
│   ├── Bootstrap-ControlPlane.ps1
│   ├── Caddyfile
│   ├── docker-compose.yml
│   └── index.html
├── community-node/
│   ├── bootstrap-community-node.sh
│   ├── Bootstrap-CommunityNode.ps1
│   ├── Caddyfile
│   ├── docker-compose.yml
│   └── index.html
└── installer/
    ├── Start-SparrowServer.sh
    ├── Start-SparrowServer.cmd
    └── app/
        ├── manager_terminal.py
        └── manager_window.py
```

---

## METHOD 1: Coolify Web UI Deployment (Cloud PaaS)

### 1.1 VPS 1 – Control Plane Setup
1. Open Coolify Dashboard & select **VPS 1**.
2. Create a new resource from Git Repository (`cbgm/Sparrow`, branch: `feature/add_config_coolify`).
3. Select Compose file path: `server/control-plane/docker-compose.yml`.
4. Domain: `control-203-0-113-195.sslip.io`.
5. Environment Variable:
   ```env
   CONTROL_PLANE_DIRECTORY_URL=https://directory-203-0-113-195.sslip.io
   ```
6. Set file mounts in Persistent Storage (Is Directory = **OFF**):
   - `Caddyfile` &rarr; `/etc/caddy/Caddyfile`
   - `index.html` &rarr; `/srv/index.html`
7. Set volume mounts for persistent data (`/data`, `/var/lib/postgresql/data`, `/run/control-plane/`).
8. Deploy.

### 1.2 VPS 2 – Community Node Setup
1. In Coolify, select **VPS 2**.
2. Create a new application pointing to `server/docker-compose.yml`.
3. Domain: `node-203-0-113-195.sslip.io`.
4. Environment Variables:
   ```env
   CONTROL_PLANE_URL=https://control-203-0-113-195.sslip.io
   CLIENT_ENDPOINT=ws://localhost:8094/v1/gateway
   MAILBOX_ENDPOINT=http://localhost:8092
   ```
5. File mounts (Is Directory = **OFF**):
   - `Caddyfile` &rarr; `/etc/caddy/Caddyfile`
   - `index.html` &rarr; `/srv/index.html`
6. Deploy.

---

## METHOD 2: Terminal SSH & Docker Compose (Manual Linux CLI)

This method deploys directly on a standard Linux VPS (Ubuntu 22.04 / 24.04 LTS or Debian 12) using SSH and Docker Compose CLI.

### 2.1 Prerequisites & Server Preparation
On both VPS 1 and VPS 2, install Docker and Git:
```bash
# Update package index and install dependencies
sudo apt update && sudo apt install -y curl git ca-certificates gnupg

# Install Docker Engine & Docker Compose Plugin
sudo install -m 0755 -d /etc/apt/keyrings
curl -fsSL https://download.docker.com/linux/ubuntu/gpg | sudo gpg --dearmor -o /etc/apt/keyrings/docker.gpg
sudo chmod a+r /etc/apt/keyrings/docker.gpg

echo \
  "deb [arch=$(dpkg --print-architecture) signed-by=/etc/apt/keyrings/docker.gpg] https://download.docker.com/linux/ubuntu \
  $(. /etc/os-release && echo "$VERSION_CODENAME") stable" | \
  sudo tee /etc/apt/sources.list.d/docker.list > /dev/null

sudo apt update && sudo apt install -y docker-ce docker-ce-cli containerd.io docker-buildx-plugin docker-compose-plugin
```

---

### 2.2 VPS 1 – Control Plane & Directory Deployment via CLI

1. **Connect to VPS 1:**
   ```bash
   ssh root@203.0.113.195
   ```

2. **Clone the Repository:**
   ```bash
   mkdir -p /opt/sparrow
   git clone https://github.com/cbgm/Sparrow.git -b feature/add_config_coolify /opt/sparrow
   cd /opt/sparrow/server/control-plane
   ```

3. **Configure Environment File (`.env`):**
   Create `.env` inside `/opt/sparrow/server/control-plane/`:
   ```env
   CONTROL_PLANE_SITE_ADDRESS=control-203-0-113-195.sslip.io
   CONTROL_PLANE_DIRECTORY_URL=https://directory-203-0-113-195.sslip.io
   POSTGRES_DB=node_registry
   POSTGRES_USER=sparrow_registry
   POSTGRES_PASSWORD=SecurePassword_Registry_2026
   ```

4. **Set Up Data Directories & Permissions:**
   ```bash
   mkdir -p /var/lib/sparrow/control-plane/data
   mkdir -p /var/lib/sparrow/control-plane/postgres
   mkdir -p /var/lib/sparrow/control-plane/redis
   mkdir -p /run/control-plane

   # Ensure writable permissions for identity storage
   chmod 700 /run/control-plane
   chown -R 1000:1000 /var/lib/sparrow/control-plane /run/control-plane
   ```

5. **Start Control Plane Stack:**
   ```bash
   docker compose up -d
   ```

6. **Verify Running Services:**
   ```bash
   docker compose ps
   docker compose logs -f --tail=50
   ```

---

### 2.3 VPS 2 – Community Node Deployment via CLI

1. **Connect to VPS 2:**
   ```bash
   ssh root@203.0.113.195
   ```

2. **Clone Repository & Navigate to Node Folder:**
   ```bash
   mkdir -p /opt/sparrow
   git clone https://github.com/cbgm/Sparrow.git -b feature/add_config_coolify /opt/sparrow
   cd /opt/sparrow/server
   ```

3. **Configure Environment File (`.env`):**
   Create `/opt/sparrow/server/.env`:
   ```env
   COMMUNITY_NODE_SITE_ADDRESS=node-203-0-113-195.sslip.io
   CONTROL_PLANE_URL=https://control-203-0-113-195.sslip.io
   CLIENT_ENDPOINT=ws://localhost:8094/v1/gateway
   MAILBOX_ENDPOINT=http://localhost:8092
   BLOB_MAXIMUM_BYTES=134217728
   BLOB_MAXIMUM_STORAGE_BYTES=10737418240
   RELAY_PRIVATE_DESTINATIONS=true
   POSTGRES_USER=sparrow_node
   POSTGRES_PASSWORD=SecurePassword_Node_2026
   ```

4. **Set Up Data & Blob Directories:**
   ```bash
   mkdir -p /var/lib/sparrow/blobs
   mkdir -p /var/lib/sparrow/node-data
   mkdir -p /var/lib/sparrow/mailbox-db
   mkdir -p /var/lib/sparrow/registry-db

   chmod 700 /var/lib/sparrow/blobs
   chown -R 1000:1000 /var/lib/sparrow
   ```

5. **Start Community Node Stack:**
   ```bash
   docker compose up -d
   ```

6. **Monitor Container Logs:**
   ```bash
   docker compose logs -f gateway federation mailbox
   ```

---

### 2.4 CLI Operations & Maintenance

- **Restart a single service:**
  ```bash
  docker compose restart gateway
  ```
- **Update images and pull updates:**
  ```bash
  git pull origin feature/add_config_coolify
  docker compose build --no-cache
  docker compose up -d --no-deps
  ```
- **Backup Data Volumes:**
  ```bash
  tar -czvf sparrow-node-backup-$(date +%F).tar.gz /var/lib/sparrow
  ```

---

## METHOD 3: Built-in Sparrow Server Launchers & Installers (Native Tooling)

Sparrow provides built-in interactive bootstrap installers for Linux, macOS, and Windows located in `server/installer/`, `server/control-plane/`, and `server/community-node/`.

### 3.1 Linux / macOS Bash Bootstrap Scripts

#### Step A: Bootstrap Control Plane
Navigate to `server/control-plane` and run:
```bash
cd server/control-plane
chmod +x bootstrap-control-plane.sh
./bootstrap-control-plane.sh
```
What it does:
- Validates Docker (24.0+) & Docker Compose (2.24.4+).
- Interactively asks for node domain/IP or configures `sparrow.conf`.
- Generates required cryptographic keys and `.env.runtime`.
- Launches Control Plane Compose stack automatically.

#### Step B: Bootstrap Community Node
Navigate to `server/community-node` and run:
```bash
cd server/community-node
chmod +x bootstrap-community-node.sh
./bootstrap-community-node.sh
```
What it does:
- Interactively queries `MODE` (`lan` or `public`).
- Queries `CONTROL_PLANE_URLS`.
- Provisions automatic `sslip.io` hostname or accepts custom domain.
- Generates node identities, setups Caddy reverse proxy, and boots Docker containers.

---

### 3.2 Interactive Manager Menu (CLI Terminal & GUI Window)

Sparrow includes an interactive manager app (`server/installer/Start-SparrowServer.sh` or `Start-SparrowServer.cmd`):

```bash
# Start the interactive installer launcher (Linux / macOS)
cd server/installer
./Start-SparrowServer.sh
```

On desktop environments, this opens a Tk GUI (`manager_window.py`). Over SSH, it automatically falls back to an interactive text terminal menu (`manager_terminal.py`).

#### Menu Options:
1. **What to install:**
   - **Combined (Control Plane + Community Node):** Installs full Control Plane and main Community Node. Default choice for standalone server operators.
   - **Community Node only:** Installs an independent Community Node that connects to an existing Control Plane.
2. **Configuration Mode:** Choose **Public** (automatic `sslip.io` DNS & HTTPS) or **LAN** (internal IP).
3. **Operations:**
   - **Start / Apply Settings:** Pulls latest GHCR service images and starts containers.
   - **Status & Diagnostics:** Displays health status of all internal microservices.
   - **Logs:** Streams unified Docker logs.
   - **Backup & Move:** Safely exports persistent volume state and migrates server installation folders.

---

### 3.3 Windows PowerShell Bootstrap Scripts

On Windows Server or Windows Desktop with Docker Desktop installed:

```powershell
# Run PowerShell Control Plane Bootstrap
Set-ExecutionPolicy -ExecutionPolicy RemoteSigned -Scope Process
.\server\control-plane\Bootstrap-ControlPlane.ps1

# Run PowerShell Community Node Bootstrap
.\server\community-node\Bootstrap-CommunityNode.ps1

# Or launch the unified Windows GUI/CLI installer
.\server\installer\Start-SparrowServer.cmd
```

---

## 4. Caddy Reverse Proxy Configurations

### 4.1 Control Plane Caddyfile (`server/control-plane/Caddyfile`)
```caddy
(sparrow_control_routes) {
    encode zstd gzip
    header {
        Strict-Transport-Security "max-age=31536000; includeSubDomains"
        X-Content-Type-Options "nosniff"
        Referrer-Policy "no-referrer"
        -Server
    }

    @root path /
    handle @root {
        redir /index 308
    }

    @index path /index
    handle @index {
        root * /srv
        rewrite * /index.html
        file_server
    }

    @directory_registration path_regexp directory_registration ^/\.well-known/sparrow-directory-registration/[A-Za-z0-9_-]{32}$
    handle @directory_registration {
        root * /srv/directory-proofs
        header Cache-Control "no-store"
        file_server
    }

    @nodes path /v1/nodes /v1/nodes/*
    handle @nodes {
        reverse_proxy node-registry:8090
    }

    @registry_health path /health/registry
    handle @registry_health {
        rewrite * /health/ready
        reverse_proxy node-registry:8090
    }

    @presence path /v1/alias-claims /v1/invitation-routes
    handle @presence {
        reverse_proxy presence-directory:8091
    }

    @presence_health path /health/presence
    handle @presence_health {
        rewrite * /health/ready
        reverse_proxy presence-directory:8091
    }

    respond 404
}

{$CONTROL_PLANE_SITE_ADDRESS} {
    import sparrow_control_routes
}
```

### 4.2 Community Node Caddyfile (`server/community-node/Caddyfile`)
```caddy
(sparrow_community_routes) {
    encode zstd gzip
    header {
        Strict-Transport-Security "max-age=31536000; includeSubDomains"
        X-Content-Type-Options "nosniff"
        Referrer-Policy "no-referrer"
        -Server
    }

    @root path /
    handle @root {
        redir /index 308
    }

    @index path /index
    handle @index {
        root * /srv
        rewrite * /index.html
        file_server
    }

    @gateway_ws path /v1/circuit
    handle @gateway_ws {
        reverse_proxy gateway:8094 {
            stream_close_delay 5m
        }
    }

    @gateway_blobs path /v1/blobs /v1/blobs/*
    handle @gateway_blobs {
        reverse_proxy gateway:8094
    }

    @gateway_info path /v1/control-planes /v1/relay
    handle @gateway_info {
        reverse_proxy gateway:8094
    }

    @link_preview path /v1/link-preview /v1/link-preview/*
    handle @link_preview {
        reverse_proxy gateway:8094
    }

    @exchange_rates path /v1/exchange-rates
    handle @exchange_rates {
        reverse_proxy gateway:8094
    }

    @gateway_health path /health/gateway
    handle @gateway_health {
        rewrite * /health/ready
        reverse_proxy gateway:8094
    }

    @federation_health path /health/federation
    handle @federation_health {
        rewrite * /health/ready
        reverse_proxy federation:8093
    }

    @mailboxes path /v1/mailboxes /v1/mailboxes/*
    handle @mailboxes {
        reverse_proxy mailbox:8092
    }

    @mailbox_health path /health/mailbox
    handle @mailbox_health {
        rewrite * /health/ready
        reverse_proxy mailbox:8092
    }

    respond 404
}

{$COMMUNITY_NODE_SITE_ADDRESS} {
    import sparrow_community_routes
}
```

---

## 5. Health Verification & Troubleshooting

### 5.1 Verification Endpoints

#### Control Plane Health (VPS 1)
```bash
curl -i https://control-203-0-113-195.sslip.io/health/registry
curl -i https://control-203-0-113-195.sslip.io/health/presence
```
*Expected output:* HTTP 200 OK with body `ready`.

#### Community Node Health (VPS 2)
```bash
curl -i https://node-203-0-113-195.sslip.io/health/gateway
curl -i https://node-203-0-113-195.sslip.io/health/federation
curl -i https://node-203-0-113-195.sslip.io/health/mailbox
```
*Expected output:* HTTP 200 OK with body `ready`.

---

### 5.2 Common Issues & Fixes Matrix

| Issue | Root Cause | Resolution |
| :--- | :--- | :--- |
| **Caddyfile Mount Error** | Caddyfile treated as directory instead of single file | In Coolify / Compose, ensure file mount `Is Directory = OFF` targeting `/etc/caddy/Caddyfile`. |
| **Missing `CLIENT_ENDPOINT`** | Compose defaults not passed into container env | Explicitly supply `CLIENT_ENDPOINT=ws://localhost:8094/v1/gateway` and `MAILBOX_ENDPOINT=http://localhost:8092`. |
| **Directory `Permission denied`** | Container user unable to write `/run/control-plane/` | Run `chown -R 1000:1000 /run/control-plane` and `chmod 700 /run/control-plane`. |
| **Directory `verified entries=0`** | No nodes registered with Directory yet | Normal state on initial boot before Community Nodes perform initial heartbeat. |
| **Circuit Blob Request Refused** | Client retained `/v1/circuit` when building blob URL | Client-side fix in `HttpBlobRemoteDataSource.kt` strips `/v1/circuit` from base URL before appending `/v1/blobs/...`. |

---

## 6. Summary Comparison of Deployment Methods

| Feature | Method 1: Coolify Web UI | Method 2: Terminal SSH & Docker | Method 3: Built-in Launchers |
| :--- | :--- | :--- | :--- |
| **Interface** | Web Browser Dashboard | Linux SSH Terminal | Interactive Terminal / GUI |
| **Setup Complexity** | Low (Click & Deploy) | Medium (Manual CLI / `.env`) | Low (Automated Script) |
| **Domain Management** | Coolify Proxy / SSL | Caddy Auto-HTTPS | Caddy Auto-HTTPS / sslip.io |
| **Updates** | Git webhook or UI button | `git pull` & `docker compose up` | `Start-SparrowServer` Update card |
| **Best For** | Cloud VPS / PaaS teams | Advanced DevOps / Custom VPS | Quick self-hosting & local testing |
