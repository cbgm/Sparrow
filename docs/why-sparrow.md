# What makes Sparrow different?

Sparrow is not trying to win by claiming that its cipher is magically stronger than every established messenger.
Its main difference is **where trust and availability live**.

Most mainstream encrypted messengers combine excellent end-to-end encryption with a provider-operated service.
Sparrow keeps end-to-end encryption on the clients too, but additionally splits the server side into multiple
Control Planes and independently hostable Community Nodes. A client can discover several authorized nodes, attach
to one of them, and move to another when the current node disappears.

That produces a different security and resilience profile.

!!! warning "Not a blanket claim that Sparrow is safer than Signal"
    Signal is a mature, widely deployed secure messenger with a highly developed cryptographic protocol and
    metadata-reduction work such as Sealed Sender. Sparrow is still an experimental project, has not had a
    completed independent security audit, and currently has a usable Android client only.

    The useful claim is narrower: **Sparrow can reduce some risks created by concentrating routing,
    availability, and infrastructure control in one service operator.** It does not currently have stronger
    evidence of cryptographic safety than Signal.

## The key idea: encrypted messaging without one mandatory messaging backend

```mermaid
flowchart LR
    subgraph Conventional[Provider-operated encrypted messenger]
        A1[Client A] --> S[Provider service]
        S --> B1[Client B]
    end

    subgraph Sparrow[Federated Sparrow]
        A2[Client A] --> N1[Community Node A]
        N1 --> N2[Community Node B]
        N2 --> B2[Client B]
        CP1[Control Plane A] -. discovery/presence .-> N1
        CP2[Control Plane B] -. discovery/presence .-> N2
    end
```

The exact Sparrow pieces are implemented by classes such as:

- `ControlPlaneDirectorySyncDataSource` — loads the external Control Plane directory;
- `SignedDirectoryControlPlaneCandidateRemoteDataSource` — verifies Control Plane candidates;
- `HttpNodeDirectoryRemoteDataSource` / `NodeDirectoryVerificationDataSource` — obtains and verifies signed Community Node descriptors;
- `HomeNodeConnection` — selects the home node and fails over between nodes;
- `FailedNodeLocalDataSource` — keeps temporarily failed nodes out of immediate reselection;
- `CircuitRunner` — keeps a circuit through relays, starting at the home node;
- `NodeRegistrationAgent` — registers/heartbeats a Community Node against reachable Control Planes;
- `MailboxStorage` / `PostgresMailboxStore` — store offline encrypted envelopes.

No individual Community Node is intended to become the permanent home of a user's account.

## Why this can be safer against some infrastructure threats

### 1. No single Community Node is mandatory

If one Community Node is shut down, unreachable, overloaded, or operated badly, clients can select another healthy
node. `HomeNodeConnection` and the node directory/failure tracking code are designed around this
assumption.

This reduces the blast radius of a **single routing-node failure or compromise**.

It does **not** make denial of service impossible. An attacker that can block every reachable node or every trusted
Control Plane can still prevent communication.

### 2. Community Nodes can be operated independently

The Community Node package is deliberately deployable by people other than the original project operator.
Nodes register themselves and advertise signed descriptors instead of requiring every user to connect to one
hardcoded server URL.

That makes the network more resistant to:

- one hosting-provider outage;
- one node operator disappearing;
- one server IP being blocked;
- one routing host becoming overloaded;
- a single operational mistake taking down all message transport.

The more genuinely independent operators and networks exist, the more meaningful this property becomes.
Running ten nodes on one account in one datacenter does not provide the same independence.

### 3. Control and message transport are separated

A Control Plane provides discovery and presence (phone alias bindings, invitation routes). Community Nodes handle
relays, circuits and mailboxes.

That split means the service responsible for publishing node information is not automatically the service carrying
every client connection and every encrypted envelope.

The important server classes reflect that boundary:

```mermaid
flowchart TB
    DIR[External Control Plane directory]
    REG[Node Registry]
    PRES[Presence Directory]
    GW[Gateway relays and circuits]
    MB[MailboxStorage]

    DIR --> REG
    REG --> GW
    GW --> MB
    GW -. two relays .-> PRES
```

### 4. Message content stays client-side

Normal encrypted Direct and Group messages are encrypted before server transport. Relays, circuits and mailbox
services work with encrypted protocol payloads/envelopes rather than chat plaintext.

Client-side implementations include:

- `SodiumTransportMessageCipher` for sealed-box Direct transport payloads;
- `SodiumGroupCryptoDataSource` and `GroupSecurityRepositoryImpl` for Group content/key handling;
- `SodiumDetachedSignatureCrypto` for detached signatures;
- `AndroidPrivateKeyStorage` for Android private-key protection at rest.

A compromised routing server can still drop, delay, replay where checks allow, or observe metadata, but normal
message confidentiality is not supposed to depend on trusting that server with plaintext.

### 5. Offline storage is not a reason to give the server plaintext

Recipient-selected mailboxes store encrypted envelopes. The mailbox capability controls access to the mailbox;
it is not a decryption key for the chat content.

This keeps "recipient is offline" from changing the fundamental message-content trust boundary.

## Is it like Tor?

**There is a useful similarity, but Sparrow is not Tor.**

The similarity is the infrastructure philosophy:

- multiple independently operated relays/nodes;
- clients should not depend permanently on one relay;
- losing one relay should not destroy the whole network;
- community-operated infrastructure can make blocking or shutdown harder.

Tor goes much further. Tor is an anonymity network: traffic is deliberately sent through a multi-hop circuit of
relays with layered onion encryption. The Tor Project describes the normal Tor Browser path as three relays.
Sparrow's app keeps 1 to 3 circuits open through 1 to 5 community relays each (Settings > Network > Onion routing,
default 2 hops), never two hops of the same declared operator, and sends every mailbox request through them, so the
mailbox node does not see the app's address. Its requests to Control Planes (node discovery, phone alias claims,
invitation route lookups) go through two relays with layered encryption. Optional decoy envelopes blur which
mailboxes a send was for. Sparrow does not add constant cover traffic, has no guard relays, and lacks the scale of
independent relays Tor relies on; with few operators, circuits get fewer hops than chosen.

```mermaid
flowchart LR
    subgraph Tor[Tor-style multi-hop circuit]
        TClient[Client] --> Guard[Relay 1]
        Guard --> Middle[Relay 2]
        Middle --> Exit[Relay 3]
        Exit --> Destination[Destination]
    end

    subgraph SC[Sparrow message routing]
        SClient[Client] --> Home[Home node, relay 1]
        Home --> Relay2[Relay 2, other operator]
        Relay2 --> NodeB[Recipient's mailbox node]
        Recipient[Recipient] --> RHome[Recipient's home node, relay 1]
        RHome --> RRelay2[Relay 2, other operator]
        RRelay2 --> NodeB
    end
```

Therefore Sparrow **must not be described as providing Tor anonymity**. Community Nodes and Control Planes can
still observe protocol metadata such as connection IPs/timing, routing activity, envelope sizes and load.

## Sparrow vs Signal vs WhatsApp vs Tor

| Property | Sparrow | Signal | WhatsApp | Tor |
|---|---|---|---|---|
| Primary purpose | Federated E2EE messaging | Private E2EE messaging | Large-scale E2EE messaging | Network anonymity/privacy |
| Message E2EE | Yes, current project crypto | Yes | Yes | Not a messaging protocol itself |
| Infrastructure model | Multiple Control Planes + independently hostable Community Nodes | Signal-operated service with strong metadata-minimization design | Meta-operated client/server service | Thousands of independently operated relays |
| Automatic relay/node failover | Yes, between authorized Community Nodes | Service implementation detail, not a user-operated federation model | Service implementation detail, not a user-operated federation model | Yes, circuits use multiple relays |
| Community can run transport nodes | Yes | Not as one shared federated Signal network | No | Yes |
| Multi-hop onion routing | Yes, 1–5 community relays (default 2), fewer when few operators run relays | No | No | Yes |
| Designed for sender/network anonymity | Partly: hides the app's address from mailbox nodes and Control Planes, but not a hardened anonymity network | Metadata minimization, but not Tor-style anonymity | No | Yes |
| Cryptographic/protocol maturity | Experimental; no completed independent audit | Very high/mature | Very high; Signal Protocol is a foundation of WhatsApp E2EE | Very high for its anonymity-network threat model |
| Current Sparrow limitation | Android usable; iOS incomplete | Mature multi-platform product | Mature multi-platform product | Different product category |

## So is Sparrow "safer" than Signal or WhatsApp?

The answer depends on **which threat you mean**.

Sparrow can have an architectural advantage when the threat is:

- one company/operator controlling every routing server;
- a single messaging backend being shut down or blocked;
- one node or hosting provider becoming unavailable;
- wanting to operate or choose independent transport infrastructure;
- limiting how much trust is placed in any one routing node for message content.

Signal currently has a major advantage when the threat is **cryptographic implementation/protocol risk**:
its protocol, clients and privacy mechanisms have had far more deployment, expert scrutiny and hardening.
Signal also deliberately minimizes retained service metadata and implements Sealed Sender to reduce what the
service learns about message senders.

WhatsApp also provides end-to-end encryption by default and Meta states that the Signal Protocol is a foundational
piece of its encryption. Sparrow's differentiator is therefore **not "WhatsApp has no encryption"**. The
difference is primarily that Sparrow is designed to let message transport be spread across independently
operated nodes rather than one provider's infrastructure.

A fair description today is:

> **Sparrow trades some of the maturity of established messengers for a federated, independently hostable
> transport architecture intended to reduce central infrastructure dependence while keeping message content
> end-to-end encrypted.**

## What Sparrow does not protect against yet

Do not infer guarantees that the current architecture does not provide:

- it is not a hardened anonymity network like Tor;
- a global observer may still correlate timing/traffic;
- infrastructure can observe some connection and routing metadata;
- a compromised client device defeats client-side confidentiality;
- a malicious server can still disrupt availability;
- the external Control Plane directory and signing/trust chain remain important bootstrap/trust inputs;
- the project has not completed an independent security audit;
- iOS is not currently a usable/supported client.

See [Threat model](security/threat-model.md), [Security overview](security/overview.md),
[Server overview](server/overview.md), and [Chats architecture](architecture/chats.md) for the detailed boundaries.

## External references for the comparison

These links describe the other systems in their own maintainers' words:

- [Signal: Sealed Sender](https://signal.org/blog/sealed-sender/)
- [Signal Protocol documentation](https://signal.org/docs/)
- [WhatsApp: About end-to-end encryption](https://faq.whatsapp.com/820124435853543)
- [Meta Engineering: WhatsApp and the Signal Protocol](https://engineering.fb.com/2024/03/06/security/whatsapp-messenger-messaging-interoperability-eu/)
- [Tor Project: How Tor works](https://support.torproject.org/about-tor/how-tor-works/overview/)
- [Tor specification: short introduction](https://spec.torproject.org/intro/index.html)
