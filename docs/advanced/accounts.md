It is possible to use KICL to track when a user is logged into a server account.

The method `User#getAccount()` provides the account if known.

### Requirements

There are a few requirements for this feature to play nice:

1. The server must support the accounts-notify capability.
    * This allows KICL to find out when a user sharing a channel with the client changes account status.
    * Query this with `CapabilityManager#getCapabilities()`.
2. The server must support the extended-join capability.
    * This allows KICL to find out a user's account when they join a channel.
    * Query this with `CapabilityManager#getCapabilities()`.
3. The server must support WHOX.
    * This allows KICL to get accounts of all users in a channel upon join.
    * Query this with `ServerInfo#hasWhoXSupport()`.
    * KICL sends its WHOX queries with the token `333` (`DefaultWhoListener.WHOX_TOKEN`) and only processes replies carrying it.
      If you send your own WHOX queries, use a different token (or none) so KICL leaves the replies to you.

### Banning by account

Servers supporting the IRCv3 `account-extban` specification advertise which extended ban matches account names via the `ACCOUNTEXTBAN` ISUPPORT parameter.
`ServerInfo#getAccountExtBanMask(String)` builds a mask from it (empty if the server doesn't advertise both `EXTBAN` and `ACCOUNTEXTBAN`):

```java
user.getAccount().ifPresent(account -> client.getServerInfo().getAccountExtBanMask(account).ifPresent(mask ->
        channel.commands().mode().add(ModeStatus.Action.ADD, client.getServerInfo().getChannelMode('b').get(), mask).execute()));
```
