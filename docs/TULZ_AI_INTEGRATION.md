# @ Tulz Ai integration

This fork adds a private, multi-device AI control plane to HomeDroid while preserving
the upstream HomeDroid server, module, networking, storage, and desktop capabilities.

## Product direction

- Product name and UI branding: **@ Tulz Ai**.
- Android app: HomeDroid-based native control surface and persistent server host.
- iPhone: browser-based command centre over the user's private network.
- Device discovery and transport: Tailscale/private-network connectivity; never expose
  worker APIs directly to the public internet.
- Existing HomeDroid capabilities remain available; Tulz-specific features are additive.

## Device roles

| Device | Role | Integration boundary |
| --- | --- | --- |
| Realme C25Y | Central controller, task router, dashboard and orchestration host | Hosts the central API and coordinates workers. |
| OPPO F9 | Local inference worker | Uses the already-existing @ Tulz Ai worker API. The app must discover/configure its endpoint rather than replace that API. |
| OnePlus 7 | Isolated trading worker | Receives queued tasks; trading actions remain approval-gated and disabled by default. |
| iPhone 14 Pro Max | Command centre | Uses the private dashboard/API; no privileged worker credentials stored in page source. |

## Integration phases

1. **Foundation and identity**
   - Add @ Tulz Ai branding and a dedicated integration settings surface.
   - Preserve upstream HomeDroid identity in legal notices and document the GPL-3.0
     derivative relationship.
2. **Secure device registry**
   - Model devices by stable user-assigned IDs, roles, endpoint, last-seen state and
     capabilities.
   - Store credentials only in Android Keystore-backed storage or the existing encrypted
     secret store. Never commit tokens, passwords, private IPs or user data.
   - Require authenticated, encrypted transport and explicit pairing.
3. **Orchestration**
   - Route general AI requests to the configured OPPO inference worker.
   - Route device operations to the appropriate worker with scoped capabilities.
   - Keep trading, destructive actions, and sensitive device operations approval-gated.
   - Add bounded timeouts, retries, idempotency keys, audit events and clear offline states.
4. **Native UI**
   - Add device cards, worker health, AI endpoint configuration, task history and approval
     inbox using the existing app architecture and localization rules.
   - Keep user-visible strings in Android locale resources (English and PT-BR).
5. **Build and verification**
   - Run the repository's existing JVM, dashboard, security and Android build checks.
   - Produce a debug/universal APK through GitHub Actions for device testing.
   - Do not claim a feature is complete until it is built and exercised on hardware.

## API compatibility

The integration must treat the OPPO F9 API as an existing service. Its address, port,
health path, authentication scheme and model endpoint are configuration inputs. Do not
recreate, overwrite or silently migrate that service.

The central controller and OnePlus worker APIs are also separate services. The Android
app should use a versioned adapter layer so HomeDroid internals do not depend directly on
worker-specific response formats.

## Safety and privacy requirements

- No public exposure of worker APIs by default.
- No hard-coded credentials or tokens in source, resources, logs or build artifacts.
- Pairing must be explicit and revocable per device.
- Trading execution stays disabled unless the user explicitly enables it; every live order
  requires a separate approval policy.
- Do not transmit personal files, chat history or device identifiers to third parties.
- Display worker connectivity and task outcomes honestly; never simulate success.

## Upstream and licensing

This repository is a derivative of HomeDroid. Preserve upstream copyright and license
notices. The upstream project is GPL-3.0; distribute the corresponding source for modified
versions in accordance with that license.
