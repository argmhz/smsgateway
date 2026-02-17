#!/usr/bin/env python3
import argparse
import asyncio
import json
import time
import websockets

CONNECTED = set()


async def handler(websocket, path, token):
    """Handles a WS connection, validates auth, and prints incoming messages."""
    # If path isn't provided (websockets>=12), try to read from request
    if not path:
        if hasattr(websocket, "request") and hasattr(websocket.request, "path"):
            path = websocket.request.path or ""
        elif hasattr(websocket, "request") and hasattr(websocket.request, "target"):
            path = websocket.request.target or ""
    # websockets>=12 uses ServerConnection with .request.headers
    auth = ""
    if hasattr(websocket, "request_headers"):
        auth = websocket.request_headers.get("Authorization", "")
    elif hasattr(websocket, "request") and hasattr(websocket.request, "headers"):
        auth = websocket.request.headers.get("Authorization", "")
    if not auth and token:
        # Fallback token in query string: ws://host/ws?token=...
        if "token=" in path:
            try:
                qs = path.split("?", 1)[1]
                params = dict(p.split("=", 1) for p in qs.split("&") if "=" in p)
                auth = f"Bearer {params.get('token', '')}"
            except Exception:
                auth = ""
    if token and auth != f"Bearer {token}":
        await websocket.close(code=4401, reason="unauthorized")
        return
    print("WS client connected")
    CONNECTED.add(websocket)
    try:
        async for message in websocket:
            print("WS recv:", message)
            try:
                data = json.loads(message)
                event = data.get("event")
                payload = data.get("payload", {})
                if event == "ping":
                    await websocket.send(json.dumps({"event": "pong", "payload": {}}))
                elif event in ("incoming_sms", "status"):
                    ack = {"event": "ack", "payload": {"ref": event, "id": str(payload.get("id", ""))}}
                    await websocket.send(json.dumps(ack))
            except Exception:
                pass
    except websockets.exceptions.ConnectionClosed:
        pass
    finally:
        CONNECTED.discard(websocket)
        print("WS client disconnected")


async def send_single(ws, job_id, to, body):
    """Sends a single send_sms job to a connected client."""
    payload = {
        "type": "send_sms",
        "id": job_id,
        "to": to,
        "body": body,
    }
    await ws.send(json.dumps(payload))


async def send_bulk(ws, batch_id, items):
    """Sends a bulk send_bulk job to a connected client."""
    payload = {
        "type": "send_bulk",
        "batchId": batch_id,
        "items": items,
    }
    await ws.send(json.dumps(payload))


async def interactive_server(host, port, token):
    """Starts a WS server compatible with multiple websockets versions."""
    async def _handler(*args):
        # websockets>=12 passes (websocket), older passes (websocket, path)
        if len(args) == 1:
            return await handler(args[0], "", token)
        return await handler(args[0], args[1], token)

    async with websockets.serve(
        _handler,
        host,
        port,
        ping_interval=None,
        ping_timeout=None,
    ) as server:
        print(f"WS provider listening on ws://{host}:{port}/ws")
        while True:
            await asyncio.sleep(1)


async def auto_sender(interval):
    """Periodically pushes a demo job to all connected clients."""
    while True:
        if CONNECTED:
            job_id = f"job_{int(time.time())}"
            payload = {
                "event": "send_sms",
                "payload": {
                    "id": job_id,
                    "to": "+4512345678",
                    "body": "Auto WS job",
                },
            }
            for ws in list(CONNECTED):
                try:
                    await ws.send(json.dumps(payload))
                except Exception:
                    pass
        await asyncio.sleep(interval)


async def interactive_client(host, port, token):
    """Interactive CLI client that connects and sends jobs."""
    uri = f"ws://{host}:{port}/ws"
    if token:
        uri = f"{uri}?token={token}"
    ws = None
    try:
        async def connect():
            conn = await websockets.connect(uri)
            print("Connected to", uri)
            return conn

        ws = await connect()
        while True:
            cmd = input("send (s/b/quit)> ").strip().lower()
            if cmd == "quit":
                break
            if cmd == "s":
                job_id = f"job_{int(time.time())}"
                try:
                    await send_single(ws, job_id, "+4512345678", "Hej fra WS")
                except websockets.exceptions.ConnectionClosed:
                    print("WS closed, reconnecting...")
                    ws = await connect()
                    await send_single(ws, job_id, "+4512345678", "Hej fra WS")
            elif cmd == "b":
                batch_id = f"batch_{int(time.time())}"
                items = [
                    {"id": f"{batch_id}_1", "to": "+4511111111", "body": "Bulk A"},
                    {"id": f"{batch_id}_2", "to": "+4522222222", "body": "Bulk B"},
                ]
                try:
                    await send_bulk(ws, batch_id, items)
                except websockets.exceptions.ConnectionClosed:
                    print("WS closed, reconnecting...")
                    ws = await connect()
                    await send_bulk(ws, batch_id, items)
            else:
                print("s=single, b=bulk, quit=exit")
    finally:
        if ws is not None:
            await ws.close()


def main():
    """CLI entrypoint for server or client mode."""
    parser = argparse.ArgumentParser()
    parser.add_argument("--host", default="0.0.0.0")
    parser.add_argument("--port", type=int, default=8082)
    parser.add_argument("--token", default="")
    parser.add_argument("--mode", choices=["server", "client"], default="server")
    parser.add_argument("--auto", type=int, default=0, help="Send auto job every N seconds")
    args = parser.parse_args()

    if args.mode == "server":
        async def run():
            server_task = asyncio.create_task(
                interactive_server(args.host, args.port, args.token)
            )
            if args.auto > 0:
                sender_task = asyncio.create_task(auto_sender(args.auto))
                await asyncio.gather(server_task, sender_task)
            else:
                await server_task
        asyncio.run(run())
    else:
        asyncio.run(interactive_client("127.0.0.1", args.port, args.token))


if __name__ == "__main__":
    main()
