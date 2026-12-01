# Installing the servers

A Sparrow network needs three servers. Install them in this order:

| Server | What it does | How many |
|---|---|---|
| **Directory** | Signed list of the Control Planes; optional phone verification for all of them. Operator-only. | one for the whole network |
| **Control Plane** | Node registry (signed node directory) and presence directory (alias claims, invitation routes). | one or more |
| **Community Node** | Mailboxes, circuit relay (gateway), federation, encrypted attachment blobs. | one or more |

Each server can be installed in three ways. All three run the same server images and the same Caddy routes;
they differ only in who starts the containers and who owns HTTPS.

| | Installer window | Terminal (SSH) | Coolify |
|---|---|---|---|
| Who starts the containers | the installer, on this computer | the installer, without a desktop | Coolify, from the Git repository |
| HTTPS | the installer's Caddy on ports 80/443 | the installer's Caddy on ports 80/443 | Coolify's proxy on ports 80/443 |
| Updates | **Updates** card / **Start** | `install` / `update` commands | a new deployment (automatic from GitHub, see below) |
| Compose files | `docker-compose.yml` + overlays | `docker-compose.yml` + overlays | `docker-compose.coolify.yml` |
| Directory | `Start-SparrowDirectory.*` | `Start-SparrowDirectory.sh install …` | `server/control-plane-directory/docker-compose.coolify.yml` |
| Control Plane + Community Node | `Start-SparrowServer.*` (Combined) | `Start-SparrowServer.sh install …` | one Coolify resource each |

!!! warning "One way per computer"
    The installer and Coolify both need ports 80 and 443. Do not run the installer on a computer that runs
    Coolify, and do not install the same server twice with two ways. Moving a server from one way to another
    means a new installation (or copying its Docker volumes, see the Coolify guide).

## 1. Installer window

The window runs on Windows, macOS and Linux with a desktop (Python 3.9+ with Tk, Docker).

**Control Plane + Community Node.** Unpack `sparrow-server-<version>-<os>.zip` from the GitHub release into a
new folder, or start `server/installer/Start-SparrowServer.*` from a source checkout. Start
`Start-SparrowServer.cmd` (Windows), `Start-SparrowServer.command` (macOS) or `./Start-SparrowServer.sh`
(Linux). Under **What to install** choose **Combined** (Control Plane + Community Node) or **Community Node
only** (a node for an existing Control Plane), choose **Public** with automatic sslip.io names or your own
domains, enter the Directory URL and click **Install**. More nodes: **Nodes...**. Details:
`server/installer/README.md`.

**Directory.** Start `Start-SparrowDirectory.*` from `server/control-plane-directory` (source checkout) or
from the `directory/` folder of the internal server build. The window shares the HTTPS proxy of a Sparrow
server running on the same computer, or runs its own Caddy. Phone verification is switched on in the same
window. Details: `server/control-plane-directory/README-INSTALL.md`.

## 2. Terminal (SSH, no desktop)

The same installer runs without a desktop. Started without arguments over SSH, `Start-SparrowServer.sh`
shows the window's options as a text menu. Every action is also a command. Example for a VPS with the
(fictional) address `203.0.113.10`:

```bash
# Directory: own proxy, automatic name directory.203-0-113-10.sslip.io
cd ~/Sparrow/server/control-plane-directory
./Start-SparrowDirectory.sh install --standalone
./Start-SparrowDirectory.sh status

# Control Plane + Community Node, Public with automatic sslip.io names
cd ~/Sparrow/server/installer
./Start-SparrowServer.sh install --component combined --mode public --auto-dns
# … or with your own domains
./Start-SparrowServer.sh install --component combined --mode public \
  --node-domain node.example.com --control-domain control.example.com
./Start-SparrowServer.sh status --component combined
```

If the Directory runs on the same computer as the Control Plane, install the Sparrow server first and the
Directory afterwards without `--standalone` (it then shares the server's proxy). Additional nodes:
`./Start-SparrowServer.sh nodes ...`. All commands: `server/installer/README.md` ("Command line"),
`server/installer/README_RUNTIME.md` and `server/control-plane-directory/README-INSTALL.md` ("Without a
desktop").

## 3. Coolify

Coolify runs the three servers from the Git repository and deploys them automatically from GitHub: the
**development** environment on every push to `develop` or a branch made from it that really changes a server,
the **production** environment on every version tag. See [Coolify deployment](coolify-deployment.md).

## After the installation

Whatever the way, check the chain once:

1. `https://<directory>/v1/control-planes` lists the Control Plane.
2. `https://<control-plane>/health/registry` and `/health/presence` answer with HTTP 200.
3. `https://<control-plane>/v1/nodes` lists the Community Node.
4. `https://<node>/health/gateway`, `/health/federation` and `/health/mailbox` answer with HTTP 200.
5. The app is built with the Directory URL (`local.properties`, see [First build](../getting-started/first-build.md)).
