package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.element.isupport.DefaultISupportChannelLen;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultChannelMode;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultUserMode;
import org.kitteh.irc.client.library.defaults.feature.DefaultActorTracker;
import org.kitteh.irc.client.library.defaults.feature.DefaultEventManager;
import org.kitteh.irc.client.library.defaults.feature.DefaultISupportManager;
import org.kitteh.irc.client.library.defaults.feature.DefaultServerInfo;
import org.kitteh.irc.client.library.defaults.listener.DefaultListeners;
import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.event.channel.ChannelInviteEvent;
import org.kitteh.irc.client.library.event.channel.ChannelModeEvent;
import org.kitteh.irc.client.library.event.channel.ChannelTargetedMessageEvent;
import org.kitteh.irc.client.library.event.channel.RequestedChannelJoinCompleteEvent;
import org.kitteh.irc.client.library.event.channel.ChannelJoinFailureEvent;
import org.kitteh.irc.client.library.event.channel.UnexpectedChannelLeaveViaKickEvent;
import org.kitteh.irc.client.library.event.channel.UnexpectedChannelLeaveViaPartEvent;
import org.kitteh.irc.client.library.event.client.ClientNegotiationCompleteEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveErrorEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveMotdEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.ISupportParameterRemovedEvent;
import org.kitteh.irc.client.library.event.user.UserModeEvent;
import org.kitteh.irc.client.library.event.user.UserNickChangeEvent;
import org.kitteh.irc.client.library.event.user.WallopsEvent;
import org.kitteh.irc.client.library.exception.KittehServerMessageException;
import org.kitteh.irc.client.library.feature.ActorTracker;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.util.CISet;
import org.kitteh.irc.client.library.util.Listener;
import org.kitteh.irc.client.library.util.StringUtil;
import org.mockito.ArgumentMatcher;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.function.Function;

/**
 * Tests the EventListener.
 */
public class DefaultEventListenerTest {
    private Client.WithManagement client;
    private ActorTracker actorTracker;
    private DefaultEventManager eventManager;
    private Listener<Exception> exceptionListener;
    private DefaultServerInfo serverInfo;

    /**
     * And then Kitteh said, let there be test!
     */
    @BeforeEach
    public void before() {
        this.client = Mockito.mock(Client.WithManagement.class);
        this.actorTracker = new DefaultActorTracker(this.client);
        this.eventManager = Mockito.spy(new DefaultEventManager(this.client));
        for (DefaultListeners listener : DefaultListeners.values()) {
            this.eventManager.registerEventListener(listener.getConstructingFunction().apply(this.client));
        }
        this.exceptionListener = Mockito.mock(Listener.class);
        this.serverInfo = Mockito.mock(DefaultServerInfo.class);
        Mockito.when(this.client.getServerInfo()).thenReturn(this.serverInfo);
        Mockito.when(this.client.getEventManager()).thenReturn(this.eventManager);
        Mockito.when(this.client.getExceptionListener()).thenReturn(this.exceptionListener);
        Mockito.when(this.serverInfo.getCaseMapping()).thenReturn(CaseMapping.ASCII);
        Mockito.when(this.client.getISupportManager()).thenReturn(new DefaultISupportManager(this.client));
    }

    // BEGIN TODO - not have this be stolen from IRCClient

    private void fireLine(String line) {
        final String[] split = line.split(" ");

        int index = 0;

        if (split[index].startsWith("@")) {
            index++;
        }

        final String actorName;
        if (split[index].startsWith(":")) {
            actorName = split[index].substring(1);
            index++;
        } else {
            actorName = "";
        }
        final Actor actor = this.actorTracker.getActor(actorName);

        if (split.length <= index) {
            throw new KittehServerMessageException(new DefaultServerMessage(line, new ArrayList<>()), "Server sent a message without a command");
        }

        final String commandString = split[index++];

        final List<String> args = this.handleArgs(split, index);

        try {
            int numeric = Integer.parseInt(commandString);
            this.eventManager.callEvent(new ClientReceiveNumericEvent(this.client, new DefaultServerMessage.NumericCommand(numeric, line, new ArrayList<>()), actor, commandString, numeric, args));
        } catch (NumberFormatException exception) {
            this.eventManager.callEvent(new ClientReceiveCommandEvent(this.client, new DefaultServerMessage.StringCommand(commandString, line, new ArrayList<>()), actor, commandString, args));
        }
    }

    private List<String> handleArgs(@NonNull String[] split, int start) {
        final List<String> argsList = new LinkedList<>();

        int index = start;
        for (; index < split.length; index++) {
            if (split[index].startsWith(":")) {
                split[index] = split[index].substring(1);
                argsList.add(StringUtil.combineSplit(split, index));
                break;
            }
            argsList.add(split[index]);
        }

        return argsList;
    }

    // END TODO

    private ArgumentMatcher<Exception> exception(Class<? extends Exception> clazz, String message) {
        return o -> (o != null) && clazz.isAssignableFrom(o.getClass()) && ((message == null) ? (o.getMessage() == null) : o.getMessage().contains(message));
    }

    private ArgumentMatcher<ISupportParameter> iSupportParameter(@NonNull String name) {
        return o -> (o != null) && o.getName().equals(name);
    }

    @SafeVarargs
    private <T> ArgumentMatcher<T> match(Class<T> clazz, Function<T, Boolean>... functions) {
        return o -> {
            if ((o == null) || !clazz.isAssignableFrom(o.getClass())) {
                return false;
            }
            for (Function<T, Boolean> function : functions) {
                if (!function.apply(o)) {
                    return false;
                }
            }
            return true;
        };
    }

    /**
     * Tests a successful welcome message.
     */
    @Test
    public void test1Welcome() {
        this.fireLine(":irc.network 001 Kitteh :Welcome to the CatNet Internet Relay Chat Network Kitteh");
        Mockito.verify(this.client, Mockito.times(1)).setCurrentNick("Kitteh");
    }

    /**
     * Tests an unsuccessful welcome message.
     */
    @Test
    public void test1WelcomeFail() {
        this.fireLine(":irc.network 001");
        Mockito.verify(this.client, Mockito.times(0)).setCurrentNick(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Nickname missing from welcome message; can't confirm")));
    }

    /**
     * Tests numeric 4.
     */
    @Test
    public void test4Version() {
        this.fireLine(":irc.network 004 Kitteh irc.network kittydis-1.3.3.7-dev DQRSZagiloswz CFILPQTbcefgijklmnopqrstvz bkloveqjfI");
        Mockito.verify(this.serverInfo, Mockito.times(1)).setAddress("irc.network");
        Mockito.verify(this.serverInfo, Mockito.times(1)).setVersion("kittydis-1.3.3.7-dev");
        this.fireLine(":irc.network 005 Kitteh CHANTYPES=# :are supported by this server");
        this.fireLine(":irc.network 005 Kitteh NETWORK=Kitteh :are supported by this server");
        Mockito.verify(this.client, Mockito.times(0)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(0)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class)));
        this.fireLine(":irc.network 251 Kitteh :There are 1 users");
        this.fireLine(":irc.network 422 Kitteh :MOTD File is missing");
        Mockito.verify(this.client, Mockito.times(1)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class, event -> "irc.network".equals(event.getServer().getName()) && event.getServerInfo().equals(this.serverInfo))));
    }

    /**
     * Tests numeric 4 without version.
     */
    @Test
    public void test4VersionNoVersion() {
        this.fireLine(":irc.network 004 Kitteh irc.network");
        this.fireLine(":irc.network 422 Kitteh :MOTD File is missing");
        Mockito.verify(this.serverInfo, Mockito.times(1)).setAddress("irc.network");
        Mockito.verify(this.serverInfo, Mockito.times(0)).setVersion(Mockito.anyString());
        Mockito.verify(this.client, Mockito.times(1)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Server version and user modes missing")));
    }

    /**
     * Tests numeric 4 without address or version.
     */
    @Test
    public void test4VersionNoAddressOrVersion() {
        this.fireLine(":irc.network 004 Kitteh");
        this.fireLine(":irc.network 422 Kitteh :MOTD File is missing");
        Mockito.verify(this.serverInfo, Mockito.times(0)).setAddress(Mockito.anyString());
        Mockito.verify(this.serverInfo, Mockito.times(0)).setVersion(Mockito.anyString());
        Mockito.verify(this.client, Mockito.times(1)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Server address, version, and user modes missing")));
    }

    /**
     * Tests that a reconnect between 004 and the end of 005 doesn't complete
     * negotiation on the new connection's first line.
     */
    @Test
    public void test4VersionThenReconnect() {
        this.fireLine(":irc.network 004 Kitteh irc.network kittydis-1.3.3.7-dev DQRSZagiloswz CFILPQTbcefgijklmnopqrstvz bkloveqjfI");
        DefaultServerInfo newServerInfo = Mockito.mock(DefaultServerInfo.class);
        Mockito.when(newServerInfo.getCaseMapping()).thenReturn(CaseMapping.ASCII);
        Mockito.when(this.client.getServerInfo()).thenReturn(newServerInfo);
        this.fireLine(":irc.network NOTICE * :*** Looking up your hostname...");
        Mockito.verify(this.client, Mockito.times(0)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(0)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class)));
        this.fireLine(":irc.network 004 Kitteh irc.network kittydis-1.3.3.7-dev DQRSZagiloswz CFILPQTbcefgijklmnopqrstvz bkloveqjfI");
        this.fireLine(":irc.network 422 Kitteh :MOTD File is missing");
        Mockito.verify(this.client, Mockito.times(1)).startSending();
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientNegotiationCompleteEvent.class, event -> event.getServerInfo() == newServerInfo)));
    }

    @Test
    public void test5ISUPPORT() {
        this.fireLine(":irc.network 005 Kitteh SAFELIST ELIST=CTU CHANTYPES=# EXCEPTS INVEX");
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("SAFELIST")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("ELIST")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("CHANTYPES")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("EXCEPTS")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("INVEX")));
        Mockito.verify(this.serverInfo, Mockito.times(5)).addISupportParameter(Mockito.any());
    }

    @Test
    public void test5ISUPPORTLonger() {
        this.fireLine(":irc.network 005 Kitteh SAFELIST ELIST=CTU CHANTYPES=# EXCEPTS INVEX :are supported by this server");
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("SAFELIST")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("ELIST")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("CHANTYPES")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("EXCEPTS")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("INVEX")));
        Mockito.verify(this.serverInfo, Mockito.times(5)).addISupportParameter(Mockito.any());
    }

    @Test
    public void test5ISUPPORTNegation() {
        DefaultServerInfo realServerInfo = new DefaultServerInfo(this.client);
        Mockito.when(this.client.getServerInfo()).thenReturn(realServerInfo);
        List<ChannelUserMode> defaultModes = realServerInfo.getChannelUserModes();
        this.fireLine(":irc.network 005 Kitteh EXCEPTS PREFIX=(qov)~@+ :are supported by this server");
        Assertions.assertTrue(realServerInfo.getISupportParameter("EXCEPTS").isPresent());
        Assertions.assertEquals(3, realServerInfo.getChannelUserModes().size());

        this.fireLine(":irc.network 005 Kitteh -EXCEPTS -PREFIX -NEVERSENT :are supported by this server");
        Assertions.assertFalse(realServerInfo.getISupportParameter("EXCEPTS").isPresent());
        Assertions.assertFalse(realServerInfo.getISupportParameter("-EXCEPTS").isPresent());
        Assertions.assertEquals(defaultModes.size(), realServerInfo.getChannelUserModes().size());
        Assertions.assertTrue(realServerInfo.getISupportParameters().isEmpty());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ISupportParameterRemovedEvent.class, event -> "EXCEPTS".equals(event.getParameter().getName()))));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ISupportParameterRemovedEvent.class, event -> "PREFIX".equals(event.getParameter().getName()))));
        Mockito.verify(this.eventManager, Mockito.times(2)).callEvent(Mockito.argThat(this.match(ISupportParameterRemovedEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    @Test
    public void test5ISUPPORTInvalidNegation() {
        this.fireLine(":irc.network 005 Kitteh -EXCEPTS=1 - INVEX :are supported by this server");
        Mockito.verify(this.serverInfo, Mockito.never()).removeISupportParameter(Mockito.anyString());
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.argThat(this.iSupportParameter("INVEX")));
        Mockito.verify(this.serverInfo, Mockito.times(1)).addISupportParameter(Mockito.any());
        Mockito.verify(this.exceptionListener, Mockito.times(2)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Invalid ISUPPORT negation")));
    }

    @Test
    public void testMOTD() {
        this.fireLine(":irc.network 375 Kitteh :- irc.network Message of the Day -");
        this.fireLine(":irc.network 372 Kitteh :-   Hello                         ");
        this.fireLine(":irc.network 372 Kitteh");
        this.fireLine(":irc.network 376 Kitteh :End of /MOTD command.             ");
        Mockito.verify(this.serverInfo, Mockito.times(1)).setMotd(Mockito.argThat(o -> (o != null) && (o.size() == 1) && o.getFirst().contains("Hello")));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "MOTD message too short")));
    }

    @Test
    public void testNoMOTD() {
        this.fireLine(":irc.network 422 Kitteh :MOTD File is missing");
        Mockito.verify(this.serverInfo, Mockito.times(1)).setMotd(Mockito.argThat(o -> (o != null) && o.isEmpty()));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientReceiveMotdEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    @Test
    public void testWALLOPS() {
        this.fireLine(":irc.network WALLOPS :Meow meow");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(WallopsEvent.class))); // TODO test message and sender
    }

    @Test
    public void testWALLOPSFail() {
        this.fireLine(":irc.network WALLOPS");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "WALLOPS message too short")));
    }

    @Test
    public void testERROR() {
        this.fireLine("ERROR :Closing Link: 127.0.0.1 (Connection timeout)");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientReceiveErrorEvent.class, event -> "Closing Link: 127.0.0.1 (Connection timeout)".equals(event.getMessage()))));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    @Test
    public void testERRORWithSource() {
        this.fireLine(":irc.network ERROR :Bye");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientReceiveErrorEvent.class, event -> "Bye".equals(event.getMessage()))));
    }

    @Test
    public void testERRORFail() {
        this.fireLine("ERROR");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(ClientReceiveErrorEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "ERROR message too short")));
    }

    private void setUpSelf(boolean tracked) {
        Mockito.when(this.client.getActorTracker()).thenReturn(this.actorTracker);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh");
        if (tracked) {
            this.actorTracker.trackUser((User) this.actorTracker.getActor("Kitteh!kitteh@meow.test"));
        }
    }

    /**
     * Tests a bare own-nick source resolving to the tracked self user, as
     * UnrealIRCd and Solanum send for NICK and user MODE.
     */
    @Test
    public void testBareSelfSourceIsUser() {
        this.setUpSelf(true);
        Actor actor = this.actorTracker.getActor("kitteh");
        Assertions.assertInstanceOf(User.class, actor);
        Assertions.assertEquals("meow.test", ((User) actor).getHost());
    }

    /**
     * Tests a bare nick that isn't our own staying a plain actor.
     */
    @Test
    public void testBareOtherSourceIsNotUser() {
        this.setUpSelf(true);
        this.actorTracker.trackUser((User) this.actorTracker.getActor("Other!other@meow.test"));
        Assertions.assertFalse(this.actorTracker.getActor("Other") instanceof User);
    }

    /**
     * Tests own NICK change with a bare-nick source while tracked (UnrealIRCd).
     */
    @Test
    public void testNickSelfBareSourceTracked() {
        this.setUpSelf(true);
        this.fireLine(":Kitteh NICK :Meow");
        Mockito.verify(this.client, Mockito.times(1)).setCurrentNick("Meow");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserNickChangeEvent.class,
                e -> e.getOldUser().getNick().equals("Kitteh"), e -> e.getNewUser().getNick().equals("Meow"))));
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Meow").isPresent());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own NICK change with a bare-nick source while not in any channel (UnrealIRCd).
     */
    @Test
    public void testNickSelfBareSourceUntracked() {
        this.setUpSelf(false);
        this.fireLine(":Kitteh NICK :Meow");
        Mockito.verify(this.client, Mockito.times(1)).setCurrentNick("Meow");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests NICK from a bare nick that isn't our own still failing.
     */
    @Test
    public void testNickOtherBareSource() {
        this.setUpSelf(true);
        this.fireLine(":Other NICK :Meow");
        Mockito.verify(this.client, Mockito.never()).setCurrentNick(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "NICK message sent for non-user")));
    }

    private void setUpIntended(String... channels) {
        CISet intended = new CISet(this.client);
        intended.addAll(List.of(channels));
        Mockito.when(this.client.getIntendedChannels()).thenReturn(intended);
    }

    /**
     * Tests a temporary JOIN failure firing an event and leaving the
     * channel intended.
     */
    @Test
    public void testJoinFailureTemporary() {
        this.setUpSelf(false);
        this.fireLine(":irc.network 473 Kitteh #Meow :Cannot join channel (+i)");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#Meow".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.INVITE_ONLY) && "Cannot join channel (+i)".equals(event.getMessage()) && !event.isRemovedFromIntended())));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 403 for an intended, untracked channel firing an event and
     * removing the channel from the intended channels.
     */
    @Test
    public void testJoinFailurePermanent() {
        this.setUpSelf(false);
        this.setUpIntended("#Meow");
        this.fireLine(":irc.network 403 Kitteh #meow :No such channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> (event.getReason() == ChannelJoinFailureEvent.Reason.NO_SUCH_CHANNEL) && event.isRemovedFromIntended())));
        Mockito.verify(this.client, Mockito.times(1)).removeIntendedChannel("#meow");
    }

    /**
     * Tests 403 and 476 not being treated as JOIN failures for a channel
     * that isn't intended, or that the client is already in.
     */
    @Test
    public void testJoinFailureOtherCommand() {
        this.setUpSelf(false);
        this.setUpIntended();
        this.fireLine(":irc.network 403 Kitteh #meow :No such channel");
        this.fireLine(":irc.network 476 Kitteh #meow :Bad Channel Mask");
        this.joinSelfDifferentCase();
        this.fireLine(":irc.network 403 Kitteh #meow :No such channel");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
    }

    /**
     * Tests a too-short JOIN failure numeric being reported.
     */
    @Test
    public void testJoinFailureTooShort() {
        this.setUpSelf(false);
        this.fireLine(":irc.network 474 Kitteh");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "JOIN failure message too short")));
    }

    /**
     * Tests a JOIN to a channel longer than CHANNELLEN still being tracked,
     * as other servers on the network may allow longer names.
     */
    @Test
    public void testJoinLongerThanChannelLen() {
        DefaultServerInfo realServerInfo = new DefaultServerInfo(this.client);
        realServerInfo.addISupportParameter(new DefaultISupportChannelLen(this.client, DefaultISupportChannelLen.NAME, "5"));
        Mockito.when(this.client.getServerInfo()).thenReturn(realServerInfo);
        this.setUpSelf(false);
        this.setUpIntended();
        this.fireLine(":Kitteh!kitteh@meow.test JOIN #meowmeow");
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#meowmeow").isPresent());
        this.fireLine(":Other!other@meow.test PRIVMSG @#meowmeow :hi");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelTargetedMessageEvent.class, event -> "#meowmeow".equals(event.getChannel().getName()))));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
        Assertions.assertFalse(realServerInfo.isValidChannel("#meowmeow"));
    }

    private void joinSelfDifferentCase() {
        this.setUpSelf(false);
        this.setUpIntended("#Meow");
        Mockito.when(this.serverInfo.isValidChannelFromServer(Mockito.anyString())).thenReturn(true);
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #meow");
    }

    /**
     * Tests own JOIN where the server uses a different case for the nick and channel.
     */
    @Test
    public void testJoinSelfDifferentCase() {
        this.joinSelfDifferentCase();
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(RequestedChannelJoinCompleteEvent.class));
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("MODE #meow");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own PART where the server uses a different case for the nick and channel.
     */
    @Test
    public void testPartSelfDifferentCase() {
        this.joinSelfDifferentCase();
        this.fireLine(":kitteh!kitteh@meow.test PART #MEOW :bye");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(UnexpectedChannelLeaveViaPartEvent.class));
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#meow").isEmpty());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own KICK where the kicker uses a different case for the nick and channel.
     */
    @Test
    public void testKickSelfDifferentCase() {
        this.joinSelfDifferentCase();
        this.fireLine(":Op!op@meow.test KICK #MEOW kitteh :bye");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(UnexpectedChannelLeaveViaKickEvent.class));
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#meow").isEmpty());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own NICK change where the server uses a different case for the old nick.
     */
    @Test
    public void testNickSelfDifferentCase() {
        this.joinSelfDifferentCase();
        this.fireLine(":kitteh!kitteh@meow.test NICK :Purr");
        Mockito.verify(this.client, Mockito.times(1)).setCurrentNick("Purr");
    }

    /**
     * Tests INVITE to an intended channel matching the nick per the casemapping, not Java's.
     */
    @Test
    public void testInviteSelfCaseMapping() {
        Mockito.when(this.serverInfo.getCaseMapping()).thenReturn(CaseMapping.RFC1459);
        Mockito.when(this.serverInfo.isValidChannelFromServer(Mockito.anyString())).thenReturn(true);
        Mockito.when(this.client.getActorTracker()).thenReturn(this.actorTracker);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh[]");
        this.setUpIntended("#Meow");
        this.fireLine(":Op!op@meow.test INVITE kitteh{} :#meow");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("JOIN #meow");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelInviteEvent.class));
    }

    /**
     * Tests a channel MODE with an unknown mode that took a parameter: the known mode still gets the right one.
     */
    @Test
    public void testChannelModeUnknownMode() {
        this.joinSelfDifferentCase();
        Mockito.when(this.serverInfo.getChannelModes()).thenReturn(List.of(new DefaultChannelMode(this.client, 'b', ChannelMode.Type.A_MASK)));
        this.fireLine(":Op!op@meow.test MODE #meow +Xb foo *!*@bad");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelModeEvent.class,
                event -> event.getStatusList().getAsString().equals("+b *!*@bad"))));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Skipped unknown mode +X with parameter foo")));
    }

    /**
     * Tests a channel MODE made only of unknown modes: reported, no event.
     */
    @Test
    public void testChannelModeOnlyUnknownModes() {
        this.joinSelfDifferentCase();
        this.fireLine(":Op!op@meow.test MODE #meow +X foo");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelModeEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Skipped unknown mode +X")));
    }

    /**
     * Tests a channel MODE missing a parameter: reported, no event.
     */
    @Test
    public void testChannelModeMissingParameter() {
        this.joinSelfDifferentCase();
        Mockito.when(this.serverInfo.getChannelModes()).thenReturn(List.of(new DefaultChannelMode(this.client, 'k', ChannelMode.Type.B_PARAMETER_ALWAYS)));
        this.fireLine(":Op!op@meow.test MODE #meow +k");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelModeEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Missing parameter for mode +k")));
    }

    /**
     * Tests RPL_CHANNELMODEIS for a tracked channel: modes are updated.
     */
    @Test
    public void testChannelModeIsTracked() {
        this.joinSelfDifferentCase();
        Mockito.when(this.serverInfo.getChannelModes()).thenReturn(List.of(
                new DefaultChannelMode(this.client, 'k', ChannelMode.Type.B_PARAMETER_ALWAYS),
                new DefaultChannelMode(this.client, 'n', ChannelMode.Type.D_PARAMETER_NEVER)));
        this.fireLine(":irc.network 324 Kitteh #meow +nk secret");
        ModeStatusList<ChannelMode> modes = this.actorTracker.getTrackedChannel("#meow").orElseThrow().getModes();
        Assertions.assertTrue(modes.containsMode('n'));
        Assertions.assertEquals("secret", modes.getByMode('k').getFirst().getParameter().orElseThrow());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests RPL_CHANNELMODEIS for an untracked channel with the key hidden, as some servers send to non-members: ignored.
     */
    @Test
    public void testChannelModeIsUntrackedHiddenKey() {
        this.joinSelfDifferentCase();
        Mockito.when(this.serverInfo.getChannelModes()).thenReturn(List.of(
                new DefaultChannelMode(this.client, 'k', ChannelMode.Type.B_PARAMETER_ALWAYS),
                new DefaultChannelMode(this.client, 'l', ChannelMode.Type.C_PARAMETER_ON_SET)));
        this.fireLine(":irc.network 324 Kitteh #other +lk");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests RPL_CHANNELMODEIS for an invalid channel name: reported.
     */
    @Test
    public void testChannelModeIsInvalidChannel() {
        this.setUpSelf(false);
        this.fireLine(":irc.network 324 Kitteh notachannel +n");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Channel mode info message sent for invalid channel name")));
    }

    /**
     * Tests a channel MODE with an empty mode string: reported, no event.
     */
    @Test
    public void testChannelModeEmpty() {
        this.joinSelfDifferentCase();
        this.fireLine(":Op!op@meow.test MODE #meow :");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelModeEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Mode change does not start with + or -")));
    }

    /**
     * Tests a user MODE with a mode missing from 004: parsed as type D, not dropped.
     */
    @Test
    public void testUserModeUnknownMode() {
        this.setUpSelf(false);
        Mockito.when(this.serverInfo.getUserModes()).thenReturn(List.of(new DefaultUserMode(this.client, 'i')));
        this.fireLine(":Kitteh MODE Kitteh :+iZ");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserModeEvent.class,
                event -> event.getStatusList().getAsString().equals("+iZ"))));
        Mockito.verify(this.client, Mockito.times(1)).updateUserModes(Mockito.argThat(list -> list.getAsString().equals("+iZ")));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests RPL_UMODEIS with a mode missing from 004.
     */
    @Test
    public void testUserModeIsUnknownMode() {
        this.setUpSelf(false);
        Mockito.when(this.serverInfo.getUserModes()).thenReturn(List.of(new DefaultUserMode(this.client, 'i')));
        this.fireLine(":irc.network 221 Kitteh +iZ");
        Mockito.verify(this.client, Mockito.times(1)).setUserModes(Mockito.argThat(list -> list.getAsString().equals("+iZ")));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }
}
