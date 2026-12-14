# Macao Online

[![CI](https://github.com/VladLunca/macao-microservices/actions/workflows/ci.yml/badge.svg)](https://github.com/VladLunca/macao-microservices/actions/workflows/ci.yml)

A multiplayer version of the card game Macao, built as Spring Boot microservices with an Angular
client. Create a room, invite friends or add bots, and play live over WebSocket.

![A game in progress](docs/table.png)

## What works today

- Accounts with JWT login
- Rooms for 2 to 6 players, with bots
- Live games: every player sees only their own hand
- A bot takes over a player who has been gone for a minute, and gives the seat back when they return
- Every finished game is published as an event, with all the moves needed to replay it

Matchmaking, ranking and player statistics are next. Their services start and register, but have no
features yet.

## Contents

- [Run it](#run-it)
- [Rules](#rules)
- [Architecture](#architecture)
- [Game protocol](#game-protocol)
- [Design decisions](#design-decisions)
- [Known limits](#known-limits)
- [Development](#development)

## Run it

You need Docker with Compose.

1. Copy the example settings:

   ```sh
   cp .env.example .env
   ```

2. In `.env`, choose values for `AUTH_DB_USERNAME`, `AUTH_DB_PASSWORD`, `RANKING_DB_USERNAME` and
   `RANKING_DB_PASSWORD`. Then generate a signing key and paste it as `AUTH_JWT_PRIVATE_KEY`:

   ```sh
   openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 \
     | openssl pkcs8 -topk8 -nocrypt -outform DER | base64 -w0
   ```

3. Start everything:

   ```sh
   docker compose up --build
   ```

Open http://localhost. The services need about a minute to find each other, so early requests can
fail. To try a game alone, add a bot, or open a second tab and sign in as someone else: each tab has
its own session.

## Rules

Everyone starts with five cards. On your turn, play a card that matches the suit or the rank of the top
card, or draw one. The first player with no cards wins.

| Card | Effect |
| --- | --- |
| 2, 3 | The next player draws 2 or 3 |
| Black joker, red joker | The next player draws 5 or 10. A joker can be played on anything; only the other joker or a card of its color can follow |
| 4 | The next player is skipped |
| 7 | Add a card of the same suit in the same move. If your move ends with a 7, draw a card |
| Ace | Choose the suit that follows |

- Attacks add up. Answer one with a playable 2, 3 or joker, or draw the whole sum.
- You can play several cards of the same rank together. The last one sets the suit.
- Several 4s played together still skip only one player.

## Architecture

```mermaid
flowchart TB
    browser[Angular client]

    subgraph docker[Docker Compose network]
        nginx[Nginx]
        gateway[gateway-service]
        auth[auth-service]
        lobby[lobby-service]
        game[game-service + game-engine]
        eureka[Eureka]
        authdb[(MySQL: users)]
        redis[(Redis: rooms and events)]
    end

    browser -- "HTTP and WebSocket" --> nginx --> gateway
    gateway -- "/api/auth" --> auth --> authdb
    gateway -- "/api/lobby" --> lobby --> redis
    gateway -- "/ws/game" --> game
    lobby -- "POST /internal/games" --> game
    game -- "game-ended stream" --> redis
    gateway -. "looks up services" .-> eureka
    lobby -. "looks up game-service" .-> eureka
```

Only Nginx, the gateway and the Eureka dashboard publish ports. The other services can be reached only
from inside the Docker network.

The services share no code apart from `game-engine`, which only `game-service` uses. They agree on JSON
and headers, and each has its own model of a player.

| Module | Port | Role |
| --- | --- | --- |
| `gateway-service` | 8080 | Single entry point. Checks the JWT and passes the user on as `X-User-Id` and `X-Username` |
| `auth-service` | 8081 | Registration and login. Signs tokens and publishes the public key |
| `lobby-service` | 8082 | Rooms, seats and bots, stored in Redis |
| `game-service` | 8090 | Runs the games in memory and talks to players over WebSocket |
| `discovery-server-service` | 8761 | Eureka |
| `game-engine` | | The rules, as a plain Java library with no dependencies |
| `frontend` | 80 | Angular client, served by Nginx |
| `matchmaking-service`, `ranking-service`, `player-stats-service` | 8083 to 8085 | Not implemented yet |

### Signing in

```mermaid
sequenceDiagram
    participant C as Client
    participant G as Gateway
    participant A as auth-service
    participant L as lobby-service

    C->>G: POST /api/auth/login
    G->>A: forward
    A-->>C: JWT signed with the private key
    C->>G: GET /api/lobby/rooms + Bearer token
    opt public key not cached
        G->>A: GET /.well-known/jwks.json
        A-->>G: public key
    end
    G->>G: check signature, issuer and expiry
    G->>G: remove any X-User-* headers from the client
    G->>L: forward with X-User-Id and X-Username
    L-->>C: rooms
```

### From room to game

```mermaid
sequenceDiagram
    participant H as Host
    participant P as Other players
    participant L as lobby-service
    participant S as game-service

    H->>L: POST /rooms/{id}/start
    L->>L: caller is the host, at least 2 seats taken
    L->>S: POST /internal/games with the seats
    S->>S: shuffle, deal, start waiting for the players
    S-->>L: gameId
    L->>L: mark the room as started
    L-->>H: room with gameId
    P->>L: GET /rooms/{id}, every 2 seconds
    L-->>P: room with gameId
    H->>S: open /ws/game/{gameId}
    P->>S: open /ws/game/{gameId}
```

### Playing a move

```mermaid
sequenceDiagram
    participant A as Ana
    participant S as game-service
    participant E as game-engine
    participant B as Bob
    participant R as Redis

    A->>S: PLAY 7♥ Q♥
    Note over S: lock this game
    S->>E: apply the move
    alt the move is illegal
        E-->>S: IllegalMoveException
        S-->>A: ERROR
    else the move is legal
        S->>S: add it to the log
        S-->>A: STATE with Ana's view
        S-->>B: STATE with Bob's view
        opt the game is over
            S->>R: add game-ended to the stream
        end
        opt a bot is next
            S->>S: schedule its turn in 0.7 s
        end
    end
    Note over S: unlock
```

### Leaving and coming back

Each human seat moves between these states:

```mermaid
stateDiagram-v2
    [*] --> Waiting: game created
    Waiting --> Playing: connects
    Playing --> Waiting: connection lost
    Waiting --> Bot: 60 s without a connection
    Bot --> Playing: connects again
```

A seat that is waiting keeps its turn, so a short network problem costs nothing. A player who never
opens the game is handled the same way as one who leaves.

### Inside game-service

```mermaid
classDiagram
    class GameService {
        +create(players)
        +move(gameId, playerId, move)
        +takeOver(gameId, playerId)
        +giveBack(gameId, playerId)
    }
    class GameSession {
        one running game
        shuffles and turns
    }
    class GameRegistry {
        <<interface>>
    }
    class GameNotifier {
        <<interface>>
    }
    class BotStrategy {
        <<interface>>
    }
    class BotTurnScheduler {
        <<interface>>
    }
    class GameEndHandler {
        <<interface>>
    }

    GameWebSocketHandler --> GameService : moves
    GameWebSocketHandler --> DisconnectTimeouts : connects and disconnects
    DisconnectTimeouts --> GameService : takeOver, giveBack
    GameService --> GameRegistry
    GameService --> GameNotifier
    GameService --> BotStrategy
    GameService --> BotTurnScheduler
    GameService --> GameEndHandler
    GameRegistry o-- GameSession
    GameSession --> Game : game-engine
    InMemoryGameRegistry ..|> GameRegistry
    WebSocketGameNotifier ..|> GameNotifier
    RandomBot ..|> BotStrategy
    DelayedBotTurnScheduler ..|> BotTurnScheduler
    FinishedGames ..|> GameEndHandler
```

`GameService` knows nothing about WebSocket, Redis or timers. In its unit tests, a
plain list stands in for the scheduler and the notifier, so a whole game between bots runs without
waiting and without threads.

## Game protocol

Connect to `/ws/game/{gameId}?access_token={token}`. The client sends moves:

```json
{ "type": "PLAY", "cards": [{ "rank": "ACE", "suit": "CLUBS" }], "chosenSuit": "HEARTS" }
```

```json
{ "type": "DRAW" }
```

The server answers with a `STATE` message after every change (your view of the table, your legal moves,
the players and the last turn), or with `ERROR` and a `message` when it refuses a move.

When a game ends, its players, winner, shuffles and turns are added to the `game-ended` Redis stream.

## Design decisions

### The rules are a separate library

`game-engine` is plain Java with no dependencies. Its tests need no Spring and no network, and they
play 1,000 random games to the end on every build. The plan is to load the same library from Python to
train a bot, so that the rules are never written twice.

**Cost:** JSON settings for engine types can't sit on the types themselves. `game-service` adds them
from outside, with a Jackson mixin.

### The client receives its legal moves

With every state, the server sends the list of moves the player can make. The client lets you pick a
card only if some legal move starts with the cards you already picked plus that one.

The alternative was to check moves in TypeScript as well. Two copies of the rules would sooner or later
disagree.

**Cost:** larger messages when a hand holds many cards of the same rank, because every order counts as
a separate move.

### Each player gets their own view

`PlayerView` holds your hand and only the number of cards of the others. It is built on the server for
each player, so reading the network traffic reveals nothing. Bots receive the same view and cannot
cheat either.

### The log stores shuffles, not a seed

A game can be rebuilt from its shuffles and moves. Storing a random seed would take less space, but the
log would then depend on Java's random generator and on the exact order of calls in the engine. With the
card orders written out, any language can read it, and old logs stay valid if the shuffling code
changes.

**Cost:** a few extra kilobytes per game.

### One lock per game

A move is applied and announced while holding the lock of that game. Without it, two updates could reach
a player in the wrong order and leave an old state on the screen. Different games never wait for each
other.

A scheduled bot turn remembers the turn number it was meant for. If anything changed in the meantime,
it does nothing, so a bot cannot play twice or play for someone who has just returned.

### Rooms use optimistic locking in Redis

Two people can take the last seat at the same moment. Each room has a version number, and a small Lua
script saves the room only if the version is still the one that was read. The loser reads the room again
and retries, up to three times.

`WATCH`/`MULTI` would also work, but needs several round trips on a dedicated connection. A lock in Redis
would need an expiry, and a slow client could outlive it. Redis runs a script as a single step.

### Plain WebSocket instead of STOMP

There is one kind of channel, a game, and two kinds of client messages. STOMP would add topics and a
broker that nothing here needs, and would make clients in other languages harder to write.

### The token travels in the WebSocket URL

Browsers can't set headers when they open a WebSocket. The gateway accepts the token as a query
parameter, but only under `/ws/`. URLs tend to end up in logs, so Nginx does not log these requests.

### Tokens are checked at the gateway

`auth-service` signs tokens with a private key that never leaves it. The gateway needs only the public
key, so checking a token takes no call to `auth-service`. Services behind the gateway trust the
`X-User-Id` header, which is safe only because the gateway removes any value sent by the client and
because their ports are not published.

**Cost:** a token cannot be revoked before it expires, one hour by default.

### The end of a game is an event

`game-service` adds the result to a Redis stream and does not know who reads it. Statistics and ranking
can be added, stopped or restarted without touching it. Unlike Redis pub/sub, a stream keeps its entries,
so a service that was down can catch up. Kafka would do the same job but is one more system to run, and
Redis is already here.

### A bot takes over instead of ending the game

When someone leaves, the others keep their game. Removing the player would have needed a new engine rule
for their cards and turns. The event marks these players as `abandoned`, so the ranking can still count
it against them.

## Known limits

- **Running games live in memory.** Restarting `game-service` ends them. The log already holds what is
  needed to rebuild a game; saving it in Redis after each move is planned.
- **`game-service` runs as a single instance.** With more, the gateway would have to send all players of
  a game to the same one.
- **An event can be lost.** If Redis is unavailable when a game ends, the failure is logged but not
  retried.
- **A connected player can stall a game** by not moving. A time limit per turn is planned.

## Development

You need Java 25 and Node.js 22. The tests also need Docker, because they start real databases.

```sh
./mvnw verify                             # build and test every service
cd frontend && npm ci && npm test         # test the client
```

To work on the client, start the stack with Docker and run `npm start` in `frontend`. It serves
http://localhost:4200 and forwards API calls to the gateway on port 8080.

GitHub Actions runs the same tests on every push and publishes the Docker images from `main`.
