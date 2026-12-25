// The meeting place of HAWK Skybound: it carries lines between the computers of one room, and finds opponents.
//
//   /host/CODE   opens a room        /join/CODE   goes into it        /match?...   waits for opponents
//
// The game itself runs on the host's computer; nothing about it is understood or kept here. A player's name and rank
// stay only as long as the connection is open.
import { DurableObject } from "cloudflare:workers";
import { ALONE, looking, pair } from "./match.js";

const CODE = /^[0-9A-HJKMNP-TV-Z]{6}$/;
// characters in one message, and messages in 10 seconds: a host deals whole games, a guest sends moves and short texts
const HOST = { longest: 200_000, most: 400 };
const GUEST = { longest: 8_000, most: 60 };
const MOST_GUESTS = 6; // three play; the others are told by the host that the room is full
const MOST_WAITING = 500;
const MOST_FROM_ONE_PLACE = 40; // a whole class may share one address
const LOST = 25_000; // the game says "ping" every 10 seconds
const DOUBTFUL = 14_000; // whoever missed one isn't given to others as an opponent

export default {
  async fetch(request, env) {
    const url = new URL(request.url);
    const [, what, code = ""] = url.pathname.split("/");
    if (what === "") return new Response("HAWK Skybound: the game server is running.\n");
    if (request.headers.get("Upgrade") !== "websocket") return new Response("Not found\n", { status: 404 });
    if (what === "match") return env.MATCHMAKER.get(env.MATCHMAKER.idFromName("all")).fetch(request);
    if ((what === "host" || what === "join") && CODE.test(code)) {
      return env.ROOM.get(env.ROOM.idFromName(code)).fetch(request);
    }
    return new Response("Not found\n", { status: 404 });
  },
};

function beats(ctx) {
  ctx.setWebSocketAutoResponse(new WebSocketRequestResponsePair("ping", "pong")); // answered without waking up
}

/** When this connection was last heard. */
function heard(ctx, ws) {
  return Math.max(ctx.getWebSocketAutoResponseTimestamp(ws)?.getTime() ?? 0, ws.deserializeAttachment().since);
}

/** Ends connections whose computer has gone without a word. */
function sweep(ctx, now, gone) {
  for (const ws of ctx.getWebSockets()) {
    if (ws.readyState === WebSocket.OPEN && now - heard(ctx, ws) > LOST) {
      gone(ws);
      end(ws);
    }
  }
}

function end(ws) {
  try {
    ws.close(1000);
  } catch {
    // it is closed already
  }
}

function tell(ws, text) {
  try {
    ws.send(text);
  } catch {
    // whoever left is reported by their own connection
  }
}

/** One room: a host and up to three guests. Every message between them passes through here. */
export class Room extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    beats(ctx);
    this.count = new Map();
  }

  host() {
    return this.ctx.getWebSockets("host").find((ws) => ws.readyState === WebSocket.OPEN);
  }

  async fetch(request) {
    const opens = new URL(request.url).pathname.startsWith("/host/");
    sweep(this.ctx, Date.now(), (ws) => this.left(ws)); // whoever lost their connection can come back at once
    const host = this.host();
    if (opens && host) return new Response("Taken\n", { status: 409 });
    if (!opens && !host) return new Response("No such room\n", { status: 404 });
    const guests = this.ctx.getWebSockets("guest").filter((ws) => ws.readyState === WebSocket.OPEN);
    if (!opens && guests.length >= MOST_GUESTS) return new Response("Full\n", { status: 403 });
    const [client, server] = Object.values(new WebSocketPair());
    this.ctx.acceptWebSocket(server, [opens ? "host" : "guest"]);
    const id = opens ? "" : crypto.randomUUID().slice(0, 8);
    server.serializeAttachment({ id, since: Date.now() });
    if (opens) {
      await this.ctx.storage.setAlarm(Date.now() + LOST);
    } else {
      tell(host, "+" + id);
    }
    return new Response(null, { status: 101, webSocket: client });
  }

  webSocketMessage(ws, message) {
    if (ws.readyState !== WebSocket.OPEN) return; // shown out already
    const may = ws.deserializeAttachment().id === "" ? HOST : GUEST;
    if (typeof message !== "string" || message.length > may.longest || !this.slowEnough(ws, may.most)) {
      this.left(ws);
      end(ws);
      return;
    }
    const { id } = ws.deserializeAttachment();
    if (id !== "") {
      const host = this.host();
      if (host) tell(host, id + "\n" + message);
      return;
    }
    // from the host: "id\nlines" for one guest, "-id" ends that guest's connection
    if (message.startsWith("-")) {
      this.guest(message.slice(1)).forEach(end);
      return;
    }
    const cut = message.indexOf("\n");
    if (cut > 0) this.guest(message.slice(0, cut)).forEach((g) => tell(g, message.slice(cut + 1)));
  }

  guest(id) {
    return this.ctx.getWebSockets("guest").filter((g) => g.deserializeAttachment().id === id);
  }

  slowEnough(ws, most) {
    const now = Date.now();
    let c = this.count.get(ws);
    if (!c || now - c.from > 10_000) this.count.set(ws, (c = { from: now, n: 0 }));
    return ++c.n <= most;
  }

  webSocketClose(ws) {
    this.left(ws);
    end(ws);
  }

  webSocketError(ws) {
    this.left(ws);
  }

  left(ws) {
    this.count.delete(ws);
    const { id } = ws.deserializeAttachment();
    if (id === "") {
      if (this.ctx.getWebSockets("host").some((h) => h !== ws && h.readyState === WebSocket.OPEN)) return;
      this.ctx.getWebSockets("guest").forEach(end); // the room is where the host is
    } else {
      const host = this.host();
      if (host) tell(host, "-" + id);
    }
  }

  async alarm() {
    sweep(this.ctx, Date.now(), (ws) => this.left(ws));
    if (this.host()) await this.ctx.storage.setAlarm(Date.now() + 20_000);
  }
}

/** Everyone who waits for opponents, in one place. */
export class Matchmaker extends DurableObject {
  constructor(ctx, env) {
    super(ctx, env);
    beats(ctx);
  }

  waiting() {
    return this.ctx.getWebSockets().filter((ws) => ws.readyState === WebSocket.OPEN)
      .map((ws) => ({ ws, ...ws.deserializeAttachment() }));
  }

  async fetch(request) {
    const q = new URL(request.url).searchParams;
    const names = q.getAll("name").map((n) => n.trim());
    const entry = {
      id: crypto.randomUUID(),
      version: q.get("v"),
      kind: q.get("kind"),
      rank: Number(q.get("rank")),
      names,
      code: q.get("code") ?? "",
      since: Date.now(),
      place: request.headers.get("CF-Connecting-IP") ?? "",
    };
    const good = entry.version && entry.version.length < 9 && ["solo", "duo"].includes(entry.kind)
      && Number.isInteger(entry.rank) && entry.rank >= 0 && entry.rank < 100 && CODE.test(entry.code)
      && names.length >= 1 && names.length <= (entry.kind === "duo" ? 2 : 1)
      && names.every((n) => n.length > 0 && n.length <= 20);
    if (!good) return new Response("Bad request\n", { status: 400 });
    const all = this.waiting();
    if (all.length >= MOST_WAITING || all.filter((e) => e.place === entry.place).length >= MOST_FROM_ONE_PLACE) {
      return new Response("Full\n", { status: 503 });
    }
    const [client, server] = Object.values(new WebSocketPair());
    this.ctx.acceptWebSocket(server);
    server.serializeAttachment(entry);
    await this.look();
    return new Response(null, { status: 101, webSocket: client });
  }

  async look() {
    const now = Date.now();
    sweep(this.ctx, now, () => {});
    const queue = this.waiting();
    const done = new Set();
    for (const m of pair(queue.filter((e) => now - heard(this.ctx, e.ws) < DOUBTFUL), now)) {
      // "-" is an empty seat, so a player who is called that needs another spelling
      const line = m.seats.map((n) => (n === null ? "-" : encodeURIComponent(n).replace(/^-$/, "%2D"))).join(" ");
      tell(m.host.ws, "HOST " + m.host.code + " " + line);
      m.guests.forEach((g) => tell(g.ws, "JOIN " + m.host.code));
      [m.host, ...m.guests].forEach((e) => {
        done.add(e);
        end(e.ws);
      });
    }
    const left = queue.filter((e) => !done.has(e));
    left.forEach((e) => tell(e.ws, "WAITING " + looking(left, e)));
    // for one who waits alone nothing changes until somebody comes or the time is up, so the server may sleep
    const next = left.length === 1 ? Math.max(now + 2000, left[0].since + ALONE + 50) : now + 2000;
    if (left.length > 0) await this.ctx.storage.setAlarm(next);
  }

  webSocketMessage(ws) {
    end(ws); // there is nothing to say here
  }

  webSocketClose(ws) {
    end(ws);
  }

  async alarm() {
    await this.look();
  }
}
