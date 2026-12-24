# The game server of HAWK Skybound

It lets players in different networks meet: rooms with a code, and "Find a match" by rank. The game itself runs on the
host's computer; the server only passes lines on. It keeps nothing: names and ranks are gone when the connection ends.

- `src/index.js`: rooms (`Room`) and the queue (`Matchmaker`), two Cloudflare Durable Objects
- `src/match.js`: who plays with whom. Four near ranks at once; ranks further apart the longer one waits; a table that
  isn't full after 20 s; computer players after 30 s
- `npm test`: the matching rules
- `npx wrangler@4 dev`: the server on this computer. Try the game with `-Dskybound.server=ws://127.0.0.1:8787`; the JUnit
  class `WebRoomTest` takes the same setting and is left out without it

## Putting it online

1. Make a free account at cloudflare.com.
2. Run `deploy.bat`, and log in when the browser opens.
3. It prints an address like `https://hawk-skybound.NAME.workers.dev`. Put it, with `wss://` instead of `https://`, into
   `HOME` in `game/src/Controller/online/Server.java`, and build the game again.

## Limits

- The free plan has a daily limit of 100,000 requests (20 messages count as one). When it is used up, the game says that
  the server can't be reached and opens rooms for the same Wi-Fi, until midnight UTC.
- Every computer reports its own player's rank, so someone who changes their file can cheat. That needs accounts.
- A changed game could open a match's room before its real host does; the match then falls through, or goes on there.
