# SMS Gateway – App Overview

## Formål
Android‑appen fungerer som en SMS‑gateway, der:
- modtager SMS’er fra telefonen og sender dem til en provider (WS)
- modtager send‑jobs fra provider (WS) og sender SMS’er ud
- holder en lokal kø, hvis der ikke er netværk eller provider‑forbindelse

## Overordnet flow (WS‑only)

### Provider → App (send‑jobs)
1. Appen forbinder til provider via WebSocket.
2. Provider sender `send_sms` eller `send_bulk`.
3. Appen gemmer job i DB (`send_jobs`) og forsøger at sende SMS via `SmsManager`.
4. Appen rapporterer status tilbage via WS (`status`).
5. Provider kvitterer med `ack` → appen sletter lokalt.

### App → Provider (incoming SMS)
1. `SmsReceiver` fanger indkommende SMS.
2. SMS gemmes i outbox (`outbox`).
3. `OutboxFlushWorker` sender `incoming_sms` over WS.
4. Provider kvitterer med `ack` → appen sletter lokalt.

## Hovedkomponenter

**WsClient**
- Håndterer WS‑forbindelse, reconnect og heartbeat (ping/pong).
- Modtager jobs fra provider og sender events tilbage.

**OutboxFlushWorker**
- Sender indkommende SMS‑events til provider.
- Respekterer backoff ved fejl.

**SendJobWorker**
- Sender SMS’er fra provider‑jobs via `SmsManager`.
- Rapporterer status over WS.

**GatewayService**
- Kører i baggrunden som foreground service.
- Starter WS‑forbindelsen stabilt.

**ConnectivityMonitor**
- Observerer netværk og styrer connect/disconnect.

## Data

**outbox**
Indkommende SMS som skal sendes til provider.

**send_jobs**
Jobs fra provider, som skal sendes som SMS.

**pending_acks**
Mid­ler­tig tracking af events, der kræver ack fra provider.

## Kørsel (dev)
1. Start WS‑mock:
```
python3 scripts/mock-ws-provider.py --port 8082 --token testtoken --mode server
```
2. App settings:
   - URL: `http://10.0.2.2:8082`
   - Token: `testtoken`

## Status UI
Forsiden viser kun overordnet status.  
