# Android Connect 4 Multiplayer

Connect 4 over the network, from a university Android course. An Android client and a small Java socket server that handles matchmaking, moves, turns and rematches.

## Project structure

- `app` - Android client application.
- `server` - Java socket server for multiplayer sessions.
- `app/src/main/java/rs/student/connect4/data/model/Board.java` - local Connect 4 board rules.
- `app/src/main/java/rs/student/connect4/net/NetworkService.java` - Android background socket communication layer.
- `app/src/main/java/rs/student/connect4/ui` - connection screen and game board UI.

## Features

- Player registration with a server.
- Available-player list and invite flow.
- Real-time move exchange over TCP sockets.
- Win detection on the Android client.
- Rematch flow after a completed game.

## Requirements

- Android Studio or Android Gradle Plugin compatible command-line setup.
- JDK 17 or newer.
- Android SDK matching the configured compile SDK.

## Build the app

```sh
./gradlew :app:assembleDebug
```

On Windows:

```powershell
.\gradlew.bat :app:assembleDebug
```

## Run the server

The server listens on port `5555` by default.

```sh
./gradlew :server:run
```

To use another port:

```sh
./gradlew :server:run --args="5556"
```

## Play

1. Start the server.
2. Install the Android app on two devices or emulators.
3. Enter server IP, port, and username on each client.
4. Select an available player and send an invite.

For Android Emulator connecting to a server running on the host machine, use `10.0.2.2` as the server IP.

## Notes

On a rematch both clients keep the same game session id and the server tells them who starts next.
