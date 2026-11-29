In addition to the [SASL mechanisms](sasl.md) which KICL supports, there are also authentication protocol classes for
popular authentication services NickServ (as implemented in Atheme) and [GameSurge](https://gamesurge.net/)'s AuthServ. These are described below:

### NickServ

The NickServ authentication protocol works by sending a private message to the "NickServ" nickname, using the `IDENTIFY`
command. The account name and password are provided:

```
PRIVMSG NickServ :IDENTIFY accountname password
```

To configure the KICL client to use the NickServ authentication class:

```java
client.getAuthManager().addProtocol(NickServ.builder(client).account("accountname").password("password").build());
```

NickServ is used with this syntax on networks which use Atheme. This includes Freenode and EsperNet amongst others.
Anope should also support this syntax. See the javadocs for more customization.

### AuthServ

[GameSurge](https://gamesurge.net/)'s AuthServ protocol uses the "auth" command and sends it to `AuthServ@services.gamesurge.net`:

```
PRIVMSG AuthServ@services.gamesurge.net :auth accountname password
```

To use the GameServ protocol with KICL:

```java
client.getAuthManager().addProtocol(new GameSurge(client, "accountname", "password"));
```

### Joining channels after identifying

These protocols send their login message as soon as the server has accepted the connection, before any channels are
joined. The service still handles it separately from the server, and so automated channel joins usually reach the server
before the login has taken effect. If a channel requires being identified (for example, `+r` channels or account-based
invite exemptions), [SASL](sasl.md) is the better option, since the server completes it before the connection registers.

Without SASL, turn off automatic channel joining and then join once the server confirms the login:

```java
Client client = Client.builder().nick("KittehBot").autoJoinChannels(false).build();
client.getAuthManager().addProtocol(NickServ.builder(client).account("accountname").password("password").build());
client.getEventManager().registerEventListener(new Object() {
    @Handler
    public void loggedIn(ClientAccountChangeEvent event) {
        if (event.getAccount().isPresent()) {
            event.getClient().joinIntendedChannels();
        }
    }

    @Handler
    public void connected(ClientNegotiationCompleteEvent event) {
        // In case no login confirmation arrives (scheduler is your own ScheduledExecutorService).
        // Joining twice is harmless.
        scheduler.schedule(() -> event.getClient().joinIntendedChannels(), 10, TimeUnit.SECONDS);
    }
});
client.addChannel("#kicl");
client.connect();
```

With automatic joining off, channels added before the connection registers, and all channels after a reconnect, wait
for `Client#joinIntendedChannels()` to be called. Channels added after registration are joined right away.
`ClientAccountChangeEvent` relies on the server sending `RPL_LOGGEDIN` (900), which most networks do.
