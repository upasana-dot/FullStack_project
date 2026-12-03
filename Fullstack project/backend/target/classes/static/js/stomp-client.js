/**
 * Lightweight zero-dependency STOMP 1.2 over native WebSocket client
 * communicating with Spring WebSocket/STOMP endpoint /ws and /app/matches/{id}/chat.
 */
class TeamUpStompClient {
    constructor() {
        this.ws = null;
        this.connected = false;
        this.subscriptions = new Map();
        this.subCounter = 0;
        this.buffer = '';
        this.onStatusChange = null;
    }

    connect(token) {
        this.disconnect();
        const proto = window.location.protocol === 'https:' ? 'wss:' : 'ws:';
        const url = `${proto}//${window.location.host}/ws`;

        return new Promise((resolve, reject) => {
            const ws = new WebSocket(url);
            this.ws = ws;

            ws.onopen = () => {
                const connectFrame =
                    `CONNECT\naccept-version:1.2\nhost:${window.location.host}\nAuthorization:Bearer ${token}\n\n\0`;
                ws.send(connectFrame);
            };

            ws.onmessage = (event) => {
                this.buffer += event.data;
                let idx;
                while ((idx = this.buffer.indexOf('\0')) !== -1) {
                    const rawFrame = this.buffer.slice(0, idx);
                    this.buffer = this.buffer.slice(idx + 1);
                    const frame = this._parseFrame(rawFrame);
                    if (!frame) continue;

                    if (frame.command === 'CONNECTED') {
                        this.connected = true;
                        this.onStatusChange?.(true);
                        resolve();
                    } else if (frame.command === 'MESSAGE') {
                        const subId = frame.headers['subscription'];
                        const cb = this.subscriptions.get(subId);
                        if (cb) {
                            try {
                                cb(JSON.parse(frame.body));
                            } catch {
                                cb(frame.body);
                            }
                        }
                    } else if (frame.command === 'ERROR') {
                        this.onStatusChange?.(false);
                        reject(new Error(frame.headers['message'] || frame.body || 'STOMP error'));
                    }
                }
            };

            ws.onerror = () => {
                this.connected = false;
                this.onStatusChange?.(false);
            };

            ws.onclose = () => {
                this.connected = false;
                this.onStatusChange?.(false);
            };
        });
    }

    subscribe(destination, callback) {
        if (!this.connected || !this.ws) return null;
        const id = `sub-${++this.subCounter}`;
        this.subscriptions.set(id, callback);
        const frame = `SUBSCRIBE\nid:${id}\ndestination:${destination}\n\n\0`;
        this.ws.send(frame);
        return () => {
            this.subscriptions.delete(id);
            if (this.connected && this.ws) {
                this.ws.send(`UNSUBSCRIBE\nid:${id}\n\n\0`);
            }
        };
    }

    send(destination, payloadObj) {
        if (!this.connected || !this.ws) {
            throw new Error('STOMP WebSocket is not connected');
        }
        const body = JSON.stringify(payloadObj);
        const frame = `SEND\ndestination:${destination}\ncontent-type:application/json\n\n${body}\0`;
        this.ws.send(frame);
    }

    disconnect() {
        this.subscriptions.clear();
        this.connected = false;
        this.buffer = '';
        if (this.ws) {
            try {
                if (this.ws.readyState === WebSocket.OPEN) {
                    this.ws.send('DISCONNECT\n\n\0');
                }
                this.ws.close();
            } catch {
                // ignore close errors
            }
            this.ws = null;
        }
        this.onStatusChange?.(false);
    }

    _parseFrame(raw) {
        const trimmed = raw.replace(/^\n+/, '');
        if (!trimmed) return null;
        const splitIdx = trimmed.indexOf('\n\n');
        const head = splitIdx === -1 ? trimmed : trimmed.slice(0, splitIdx);
        const body = splitIdx === -1 ? '' : trimmed.slice(splitIdx + 2);
        const lines = head.split('\n');
        const command = lines[0].trim();
        const headers = {};
        for (let i = 1; i < lines.length; i++) {
            const colon = lines[i].indexOf(':');
            if (colon > 0) {
                headers[lines[i].slice(0, colon).trim()] = lines[i].slice(colon + 1).trim();
            }
        }
        return { command, headers, body };
    }
}

