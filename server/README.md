# Connect 4 Server

Small Java TCP server for the Android Connect 4 client.

## Protocol Summary

- `REGISTER|username`
- `AVAILABLE|user1,user2`
- `INVITE|username`
- `INVITE_RESPONSE|username|ACCEPT|REJECT`
- `GAME_START|gameId|YOU_START|opponent`
- `GAME_START|gameId|OPPONENT_START|opponent`
- `MOVE|gameId|column`
- `REMATCH_OFFER|gameId`
- `REMATCH_RESPONSE|gameId|ACCEPT|REJECT`

## Run

```sh
../gradlew :server:run
```
