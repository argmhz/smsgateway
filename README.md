# SMS Gateway (Android)

Minimal Android-baseret SMS gateway med offline‑outbox og WebSocket‑provider.

## WebSocket API (eneste kanal)

Base URL eksempel: `http://10.0.2.2:8082`  
Appen forbinder til `ws://<host>/ws` (afledt af base‑URL).

### Provider → App (single)
```json
{
  "event": "send_sms",
  "payload": {
    "id": "job_123",
    "to": "+4512345678",
    "body": "Hej!"
  }
}
```

### Provider → App (bulk)
```json
{
  "event": "send_bulk",
  "payload": {
    "batchId": "batch_abc",
    "items": [
      {"id":"job_1","to":"+451...","body":"A"},
      {"id":"job_2","to":"+451...","body":"B"}
    ]
  }
}
```

### App → Provider (ack)
```json
{ "event": "ack", "payload": { "id": "job_123" } }
```

### App → Provider (status)
```json
{
  "event": "status",
  "payload": {
    "id": "job_123",
    "batchId": "batch_abc",
    "status": "sent|failed",
    "timestamp": 1700000000000
  }
}
```

### App → Provider (incoming SMS)
```json
{
  "event": "incoming_sms",
  "payload": {
    "id": "local_123",
    "direction": "incoming",
    "address": "+4512345678",
    "body": "Beskedtekst",
    "timestamp": 1700000000000
  }
}
```

### App → Provider (ping)
```json
{ "event": "ping", "payload": {} }
```

### Provider → App (pong)
```json
{ "event": "pong", "payload": {} }
```

### Provider → App (ack for app events)
Når provider har modtaget `incoming_sms` eller `status`, send:
```json
{ "event": "ack", "payload": { "ref": "incoming_sms|status", "id": "..." } }
```

## Heartbeat
- Appen sender `ping` hvert ~10s og forventer `pong`.
- Hvis der ikke kommer `pong` inden ~25s, markeres forbindelsen som nede og reconnect startes.

## Lokalt udviklingsflow

### Mock WS‑provider
Start en lokal WS‑mock:
```bash
python3 scripts/mock-ws-provider.py --port 8082 --token testtoken --mode server
```

Send jobs (interaktivt):
```bash
python3 scripts/mock-ws-provider.py --port 8082 --token testtoken --mode client
```

### Android settings (emulator)
- Provider URL: `http://10.0.2.2:8082`
- Token: `testtoken`

## Noter
- Hvis der ikke er netværk, gemmes beskeder i outbox og sendes senere over WS.
