# Hyperflow RPC Usage Guide

This directory contains the modernized communication spec for Hyperflow services using **Cap'n Proto** and **Cap'n Web**.

## 1. Files

- `hyperflow.capnp`: The formal language-agnostic schema. Use this to generate bindings for Rust/Kotlin/Python.
- `hyperflow-rpc.ts`: Ergonomic TypeScript interfaces for use with [capnweb](https://github.com/cloudflare/capnweb) in extensions and web components.

## 2. Handshake Flow

All clients (Extensions, Mobile) follow this flow:

1. **Connection**: Client connects to Hub via WebSocket.
2. **Handshake**: Client calls `Hub.connect(info, controller)`.
   - `info`: Identifies the client (e.g., `vscode`).
   - `controller`: A stub provided by the client so the Hub can send commands back (e.g., `openFile`).
3. **Session**: Hub returns a `HubSession` object.
4. **Interaction**: Client uses the session to get specific managers (`getGit()`, `getFs()`).

## 3. Example (VSCode Extension)

```typescript
import { Hub } from './schema/hyperflow-rpc';

async function setup() {
  const hub: Hub = // ... connect via capnweb ...

  // Provide our capabilities to the Hub
  const myController = {
    async execute(cmd) {
      if (cmd.type === 'openFile') {
        // ... vscode open logic ...
      }
    }
  };

  const session = await hub.connect({ id: 'my-vs', type: 'vscode' }, myController);

  // Use session
  const git = await session.getGit();
  console.log(await git.getCurrentBranch());
}
```

## 4. Why this works

- **Promise Pipelining**: You can call `(await (await hub.connect(...)).getGit()).getCurrentBranch()` and it will efficiently batch where possible.
- **Strong Typing**: No more guessing JSON payloads (`{ type: "vscode_insert" }` vs `{ method: "browser_log" }`).
- **Walkie Talkie**: Mobile apps use `streamVoice()` to push audio chunks directly into the STT engine on the Hub.
