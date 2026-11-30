package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.element.isupport.DefaultISupportChannelLen;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultChannelMode;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultChannelUserMode;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultUserMode;
import org.kitteh.irc.client.library.defaults.feature.DefaultActorTracker;
import org.kitteh.irc.client.library.defaults.feature.DefaultEventManager;
import org.kitteh.irc.client.library.defaults.feature.DefaultISupportManager;
import org.kitteh.irc.client.library.defaults.feature.DefaultServerInfo;
import org.kitteh.irc.client.library.defaults.listener.DefaultListeners;
import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.element.CapabilityState;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.event.channel.ChannelInviteEvent;
import org.kitteh.irc.client.library.event.channel.ChannelJoinEvent;
import org.kitteh.irc.client.library.event.channel.ChannelModeEvent;
import org.kitteh.irc.client.library.event.channel.ChannelTargetedMessageEvent;
import org.kitteh.irc.client.library.event.channel.ChannelUsersUpdatedEvent;
import org.kitteh.irc.client.library.event.channel.RequestedChannelJoinCompleteEvent;
import org.kitteh.irc.client.library.event.channel.ChannelJoinFailureEvent;
import org.kitteh.irc.client.library.event.channel.UnexpectedChannelLeaveViaKickEvent;
import org.kitteh.irc.client.library.event.channel.UnexpectedChannelLeaveViaPartEvent;
import org.kitteh.irc.client.library.event.client.ClientAccountChangeEvent;
import org.kitteh.irc.client.library.event.client.ClientAwayStatusChangeEvent;
import org.kitteh.irc.client.library.event.client.ClientNegotiationCompleteEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveErrorEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveMotdEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.client.FailEvent;
import org.kitteh.irc.client.library.event.client.SaslFailureEvent;
import org.kitteh.irc.client.library.event.client.SaslSuccessEvent;
import org.kitteh.irc.client.library.event.client.StandardReplyEvent;
import org.kitteh.irc.client.library.event.client.ISupportParameterRemovedEvent;
import org.kitteh.irc.client.library.event.connection.ClientConnectionClosedEvent;
import org.kitteh.irc.client.library.event.user.MonitoredNickOnlineEvent;
import org.kitteh.irc.client.library.event.user.UserHostnameChangeEvent;
import org.kitteh.irc.client.library.event.user.UserUserStringChangeEvent;
import org.kitteh.irc.client.library.event.user.UserRealnameChangeEvent;
import org.kitteh.irc.client.library.event.user.UserModeEvent;
import org.kitteh.irc.client.library.event.user.UserNickChangeEvent;
import org.kitteh.irc.client.library.event.user.WallopsEvent;
import org.kitteh.irc.client.library.exception.KittehServerMessageException;
import org.kitteh.irc.client.library.feature.ActorTracker;
import org.kitteh.irc.client.library.event.capabilities.CapabilitiesRejectedEvent;
import org.kitteh.irc.client.library.event.user.WhoisEvent;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.util.CISet;
import org.kitteh.irc.client.library.util.Listener;
import org.kitteh.irc.client.library.util.StringUtil;
import org.mockito.ArgumentMatcher;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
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
    private CapabilityManager.WithManagement capabilityManager;

    /**
     * And then Kitteh said, let there be test!
     */
    @BeforeEach
    @SuppressWarnings("unchecked")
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
        this.capabilityManager = Mockito.mock(CapabilityManager.WithManagement.class);
        Mockito.when(this.capabilityManager.getCapability(Mockito.anyString())).thenReturn(Optional.empty());
        Mockito.when(this.client.getCapabilityManager()).thenReturn(this.capabilityManager);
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
     * Tests that a rejected CAP request doesn't change enabled capabilities.
     */
    @Test
    public void testCapNakChangesNothing() {
        this.fireLine(":irc.network CAP * NAK :sasl -away-notify");
        Mockito.verify(this.capabilityManager, Mockito.never()).updateCapabilities(Mockito.any());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(CapabilitiesRejectedEvent.class)));
    }

    /**
     * Tests that a rejected multi-capability request is retried one capability at a time during negotiation.
     */
    @Test
    public void testCapNakRetriesSeparately() {
        Mockito.when(this.capabilityManager.isNegotiating()).thenReturn(true);
        this.fireLine(":irc.network CAP * NAK :away-notify -chghost");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineImmediately("CAP REQ :away-notify");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineImmediately("CAP REQ :-chghost");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately("CAP END");

        // A single capability isn't retried, and negotiation can end
        this.fireLine(":irc.network CAP * NAK :away-notify ");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineImmediately("CAP REQ :away-notify");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineImmediately("CAP END");
    }

    /**
     * Tests that a rejected request isn't retried after negotiation.
     */
    @Test
    public void testCapNakNotRetriedAfterNegotiation() {
        Mockito.when(this.capabilityManager.isNegotiating()).thenReturn(false);
        this.fireLine(":irc.network CAP * NAK :away-notify chghost");
        Mockito.verify(this.client, Mockito.never()).sendRawLineImmediately(Mockito.startsWith("CAP"));
    }

    /**
     * Tests CHGHOST and SETNAME for a user who isn't tracked (e.g. extended-monitor).
     */
    @Test
    public void testUntrackedUserInfoChanges() {
        Mockito.when(this.client.getActorTracker()).thenReturn(this.actorTracker);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh");
        this.fireLine(":Bob!bob@old.host CHGHOST newbob new.host");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserHostnameChangeEvent.class,
                event -> "old.host".equals(event.getOldUser().getHost()) && "new.host".equals(event.getNewUser().getHost()) && "bob".equals(event.getNewUser().getUserString()))));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserUserStringChangeEvent.class,
                event -> "bob@old.host".equals(event.getOldUser().getUserString() + '@' + event.getOldUser().getHost()) && "Bob!newbob@new.host".equals(event.getNewUser().getName()))));
        this.fireLine(":Bob!bob@old.host SETNAME :Robert Bob");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class,
                event -> event.getOldUser().getRealName().isEmpty() && "Robert Bob".equals(event.getNewUser().getRealName().orElse(null)) && "Bob".equals(event.getNewUser().getNick()))));
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Bob").isEmpty());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests SETNAME for a tracked user in a shared channel.
     */
    @Test
    public void testSetNameTrackedUser() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        Channel before = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        this.fireLine(":Cat!~cat@cat.test SETNAME :Cat Person");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class,
                event -> event.getOldUser().getRealName().isEmpty() && "Cat Person".equals(event.getNewUser().getRealName().orElse(null)))));
        Assertions.assertEquals("Cat Person", this.actorTracker.getTrackedUser("Cat").orElseThrow().getRealName().orElseThrow());
        Assertions.assertTrue(this.actorTracker.isStale(before));
        Assertions.assertEquals("Cat Person", this.actorTracker.getTrackedChannel("#meow").orElseThrow().getUser("Cat").orElseThrow().getRealName().orElseThrow());
        Mockito.verify(this.client, Mockito.never()).setRealName(Mockito.any());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests SETNAME about the client updating its realname, while tracked
     * in a channel and the server uses a different nick case.
     */
    @Test
    public void testSetNameSelfTracked() {
        this.joinSelfWho(false);
        this.fireLine(":kitteh!kitteh@meow.test SETNAME :New Kitteh");
        Mockito.verify(this.client, Mockito.times(1)).setRealName("New Kitteh");
        Assertions.assertEquals("New Kitteh", this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getRealName().orElseThrow());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class,
                event -> "New Kitteh".equals(event.getNewUser().getRealName().orElse(null)))));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests SETNAME about the client updating its realname when it isn't
     * in any channel.
     */
    @Test
    public void testSetNameSelfUntracked() {
        this.setUpSelf(false);
        this.fireLine(":Kitteh!kitteh@meow.test SETNAME :New Kitteh");
        Mockito.verify(this.client, Mockito.times(1)).setRealName("New Kitteh");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class,
                event -> "New Kitteh".equals(event.getNewUser().getRealName().orElse(null)))));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests the spec's FAIL replies to SETNAME firing FailEvents without
     * changing the client's realname.
     */
    @Test
    public void testSetNameFail() {
        this.setUpSelf(true);
        this.fireLine(":irc.network FAIL SETNAME INVALID_REALNAME :Realname is not valid");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(FailEvent.class,
                event -> "SETNAME".equals(event.getCommand()) && StandardReplyEvent.Fails.SETNAME_INVALID_REALNAME.equals(event.getCode())
                        && event.getContext().isEmpty() && "Realname is not valid".equals(event.getDescription()))));
        this.fireLine(":irc.network FAIL SETNAME CANNOT_CHANGE_REALNAME :Slow down your realname changes");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(FailEvent.class,
                event -> "SETNAME".equals(event.getCommand()) && StandardReplyEvent.Fails.SETNAME_CANNOT_CHANGE_REALNAME.equals(event.getCode())
                        && "Slow down your realname changes".equals(event.getDescription()))));
        Mockito.verify(this.client, Mockito.never()).setRealName(Mockito.any());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getRealName().isEmpty());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests malformed SETNAME messages.
     */
    @Test
    public void testSetNameInvalid() {
        this.setUpSelf(false);
        this.fireLine(":Kitteh!kitteh@meow.test SETNAME");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Invalid number of parameters for SETNAME message")));
        this.fireLine(":Kitteh!kitteh@meow.test SETNAME Two Words");
        Mockito.verify(this.exceptionListener, Mockito.times(2)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Invalid number of parameters for SETNAME message")));
        this.fireLine(":irc.network SETNAME :Server Name");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "Invalid actor for SETNAME message")));
        Mockito.verify(this.client, Mockito.never()).setRealName(Mockito.any());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(UserRealnameChangeEvent.class)));
    }

    /**
     * Tests RPL_LOGGEDIN and RPL_LOGGEDOUT setting the client's account.
     */
    @Test
    public void testLoggedInOut() {
        Mockito.when(this.client.getActorTracker()).thenReturn(this.actorTracker);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh");
        this.fireLine(":irc.network 900 Kitteh Kitteh!kitteh@host kittyacct :You are now logged in as kittyacct");
        Mockito.verify(this.client, Mockito.times(1)).setAccount("kittyacct");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class, event -> event.getAccount().equals(Optional.of("kittyacct")))));

        // Already logged in as that account: no event
        Mockito.when(this.client.getAccount()).thenReturn(Optional.of("kittyacct"));
        this.fireLine(":irc.network 900 Kitteh Kitteh!kitteh@host kittyacct :You are now logged in as kittyacct");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class)));

        this.fireLine(":irc.network 901 Kitteh Kitteh!kitteh@host :You are now logged out");
        Mockito.verify(this.client, Mockito.times(1)).setAccount(null);
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class, event -> event.getAccount().isEmpty())));

        this.fireLine(":irc.network 900 Kitteh Kitteh!kitteh@host");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "RPL_LOGGEDIN message too short")));
    }

    /**
     * Tests RPL_SASLSUCCESS firing a success event.
     */
    @Test
    public void testSaslSuccess() {
        this.fireLine(":irc.network 903 Kitteh :SASL authentication successful");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslSuccessEvent.class, event -> "SASL authentication successful".equals(event.getMessage()))));
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests each SASL failure numeric firing a failure event with its reason,
     * and RPL_SASLMECHS mechanisms attaching to the next failure only.
     */
    @Test
    public void testSaslFailure() {
        this.fireLine(":irc.network 902 Kitteh :You must use a nick assigned to you");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class, event -> (event.getReason() == SaslFailureEvent.Reason.NICK_LOCKED) && "You must use a nick assigned to you".equals(event.getMessage()) && event.getAvailableMechanisms().isEmpty())));

        this.fireLine(":irc.network 908 Kitteh PLAIN,EXTERNAL :are available SASL mechanisms");
        this.fireLine(":irc.network 904 Kitteh :SASL authentication failed");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class, event -> (event.getReason() == SaslFailureEvent.Reason.FAILED) && event.getAvailableMechanisms().equals(List.of("PLAIN", "EXTERNAL")))));

        this.fireLine(":irc.network 905 Kitteh :SASL message too long");
        this.fireLine(":irc.network 906 Kitteh :SASL authentication aborted");
        this.fireLine(":irc.network 907 Kitteh");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class, event -> (event.getReason() == SaslFailureEvent.Reason.TOO_LONG) && event.getAvailableMechanisms().isEmpty())));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class, event -> event.getReason() == SaslFailureEvent.Reason.ABORTED)));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class, event -> (event.getReason() == SaslFailureEvent.Reason.ALREADY_AUTHENTICATED) && event.getMessage().isEmpty())));
        Mockito.verify(this.eventManager, Mockito.times(5)).callEvent(Mockito.argThat(this.match(SaslFailureEvent.class)));
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(SaslSuccessEvent.class)));

        this.fireLine(":irc.network 908 Kitteh");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "RPL_SASLMECHS message too short")));
    }

    /**
     * Tests an account-notify ACCOUNT message about the client setting its
     * account, and one about another user not doing so.
     */
    @Test
    public void testAccountMessageAboutSelf() {
        Mockito.when(this.client.getActorTracker()).thenReturn(this.actorTracker);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh");
        this.fireLine(":Bob!bob@host ACCOUNT bobacct");
        Mockito.verify(this.client, Mockito.never()).setAccount(Mockito.any());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class)));

        this.fireLine(":kitteh!kitteh@host ACCOUNT kittyacct");
        Mockito.verify(this.client, Mockito.times(1)).setAccount("kittyacct");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class, event -> event.getAccount().equals(Optional.of("kittyacct")))));

        // RPL_LOGGEDIN for the same account (sent alongside ACCOUNT by some services): no second event
        Mockito.when(this.client.getAccount()).thenReturn(Optional.of("kittyacct"));
        this.fireLine(":irc.network 900 Kitteh Kitteh!kitteh@host kittyacct :You are now logged in as kittyacct");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class)));

        this.fireLine(":Kitteh!kitteh@host ACCOUNT *");
        Mockito.verify(this.client, Mockito.times(1)).setAccount(null);
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAccountChangeEvent.class, event -> event.getAccount().isEmpty())));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests MONITOR online targets sent as full masks.
     */
    @Test
    public void testMonitorOnlineMask() {
        this.fireLine(":irc.network 730 Kitteh :Bob!bob@host,Alice");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(MonitoredNickOnlineEvent.class, event -> "Bob".equals(event.getNick()) && event.getMask().equals(Optional.of("Bob!bob@host")))));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(MonitoredNickOnlineEvent.class, event -> "Alice".equals(event.getNick()) && event.getMask().isEmpty())));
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
    public void test5ISUPPORTUtf8Only() {
        DefaultServerInfo realServerInfo = new DefaultServerInfo(this.client);
        Mockito.when(this.client.getServerInfo()).thenReturn(realServerInfo);
        Assertions.assertFalse(realServerInfo.isUtf8Only());

        this.fireLine(":irc.network 005 Kitteh CHANTYPES=# NETWORK=Kitteh :are supported by this server");
        Assertions.assertFalse(realServerInfo.isUtf8Only());

        this.fireLine(":irc.network 005 Kitteh UTF8ONLY WHOX :are supported by this server");
        Assertions.assertTrue(realServerInfo.isUtf8Only());
        Assertions.assertInstanceOf(ISupportParameter.Utf8Only.class, realServerInfo.getISupportParameter(ISupportParameter.Utf8Only.NAME).orElseThrow());

        this.fireLine(":irc.network 005 Kitteh -UTF8ONLY :are supported by this server");
        Assertions.assertFalse(realServerInfo.isUtf8Only());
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
     * Sets up channels with a JOIN awaiting a reply, each resolved once.
     */
    private void setUpPending(String... channels) {
        CISet pending = new CISet(this.client);
        pending.addAll(List.of(channels));
        Mockito.when(this.client.resolvePendingJoin(Mockito.anyString())).thenAnswer(invocation -> pending.remove(invocation.<String>getArgument(0)));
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
        this.setUpPending("#Meow");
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
     * Tests 479 for an intended, untracked channel firing an event and
     * removing the channel from the intended channels.
     */
    @Test
    public void testJoinFailureBadChannelName() {
        this.setUpSelf(false);
        this.setUpIntended("#Reserved");
        this.setUpPending("#Reserved");
        this.fireLine(":irc.network 479 Kitteh #reserved :Illegal channel name");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#reserved".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.BAD_CHANNEL_NAME) && "Illegal channel name".equals(event.getMessage()) && event.isRemovedFromIntended())));
        Mockito.verify(this.client, Mockito.times(1)).removeIntendedChannel("#reserved");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 479 not being treated as a JOIN failure for a channel that isn't
     * intended, such as a MODE +f target, or one the client is already in,
     * or for Bahamut's form naming only the illegal tail of the name.
     */
    @Test
    public void testJoinFailureBadChannelNameOtherUse() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        this.fireLine(":irc.network 479 Kitteh #forward :Illegal channel name");
        this.fireLine(":irc.network 479 Kitteh \u0001ow :Channel name contains illegal characters");
        this.joinSelfDifferentCase();
        this.fireLine(":irc.network 479 Kitteh #meow :Illegal channel name");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 437 and 477 for an intended, untracked channel firing an event
     * and leaving the channel intended.
     */
    @Test
    public void testJoinFailureAmbiguousIntended() {
        this.setUpSelf(false);
        this.setUpIntended("#Meow", "#Purr");
        this.setUpPending("#Meow", "#Purr");
        Mockito.when(this.client.getRequestedNick()).thenReturn("Kitteh");
        this.fireLine(":irc.network 437 Kitteh #meow :Nick/channel is temporarily unavailable");
        this.fireLine(":irc.network 477 Kitteh #purr :Cannot join channel (+r) - you need to be logged into your NickServ account");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#meow".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.TEMPORARILY_UNAVAILABLE) && !event.isRemovedFromIntended())));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#purr".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.NEEDS_REGISTRATION) && !event.isRemovedFromIntended())));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 437 and 477 not being treated as JOIN failures when they are
     * about a nick, a channel that isn't intended, or a channel the client
     * is already in.
     */
    @Test
    public void testJoinFailureAmbiguousOtherUse() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        Mockito.when(this.client.getRequestedNick()).thenReturn("Kitteh");
        this.fireLine(":irc.network 437 Kitteh Kitty :Nick/channel is temporarily unavailable"); // Nick delay
        this.fireLine(":irc.network 477 Kitteh Cat :You must be registered to send a direct message to this user");
        this.fireLine(":irc.network 477 Kitteh #other :You need to be identified to a registered account to message this channel");
        this.fireLine(":irc.network 437 Kitteh #other :Nick/channel is temporarily unavailable");
        this.joinSelfDifferentCase();
        this.fireLine(":irc.network 437 Kitteh #meow :Cannot change nickname while banned on channel");
        this.fireLine(":irc.network 477 Kitteh #meow :Channel doesn't support modes");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 403, 476 and 479 for an intended channel with no JOIN sent yet,
     * as with auto-join disabled, being ignored and leaving it intended.
     */
    @Test
    public void testJoinFailureIntendedNotPending() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        this.fireLine(":irc.network 403 Kitteh #meow :No such channel");
        this.fireLine(":irc.network 476 Kitteh #meow :Bad Channel Mask");
        this.fireLine(":irc.network 479 Kitteh #meow :Illegal channel name");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
    }

    /**
     * Tests a 477 refusing a message to a channel whose JOIN already failed
     * not being reported as a second join failure.
     */
    @Test
    public void testJoinFailureMessageRefusalAfterJoinFailure() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        this.setUpPending("#meow");
        this.fireLine(":irc.network 477 Kitteh #meow :You need to be identified to a registered account to join this channel");
        this.fireLine(":irc.network 477 Kitteh #meow :You need to be identified to a registered account to message this channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
    }

    /**
     * Tests an error numeric without a reason resolving the pending JOIN, so
     * a later 477 for the channel is ignored.
     */
    @Test
    public void testJoinFailureUnknownNumericResolves() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        this.setUpPending("#meow");
        this.fireLine(":irc.network 520 Kitteh #meow :Cannot join channel (+O)");
        this.fireLine(":irc.network 477 Kitteh #meow :You need to be identified to a registered account to message this channel");
        Mockito.verify(this.client, Mockito.times(2)).resolvePendingJoin("#meow");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests JOIN refusals numbered above 599 (InspIRCd's 926 and UnrealIRCd's
     * 972) resolving the pending JOIN, so a later 477 is ignored.
     */
    @Test
    public void testJoinFailureHighNumericResolves() {
        this.setUpSelf(false);
        this.setUpIntended("#denied", "#restricted");
        this.setUpPending("#denied", "#restricted");
        this.fireLine(":irc.network 926 Kitteh #denied :Channel #denied is forbidden: No");
        this.fireLine(":irc.network 972 Kitteh #restricted :You must be connected for at least 60 seconds");
        this.fireLine(":irc.network 477 Kitteh #denied :You need to be identified to a registered account to message this channel");
        this.fireLine(":irc.network 477 Kitteh #restricted :You need to be identified to a registered account to message this channel");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a numeric below 400 naming the channel, such as a reply to a
     * query sent before the JOIN, not resolving the pending JOIN.
     */
    @Test
    public void testJoinFailureLowNumericDoesNotResolve() {
        this.setUpSelf(false);
        this.setUpIntended("#meow");
        this.setUpPending("#meow");
        this.fireLine(":irc.network 324 Kitteh #meow +ntR");
        this.fireLine(":irc.network 477 Kitteh #meow :You need to be identified to a registered account to join this channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> event.getReason() == ChannelJoinFailureEvent.Reason.NEEDS_REGISTRATION)));
    }

    /**
     * Tests FAIL JOIN resolving the first of its context parameters with a
     * pending JOIN, here the old name in CHANNEL_RENAMED, and not the new one.
     */
    @Test
    public void testJoinFailureFailJoinResolves() {
        this.setUpSelf(false);
        this.setUpIntended("#old", "#new");
        this.setUpPending("#old", "#new");
        this.fireLine(":irc.network FAIL JOIN CHANNEL_RENAMED #old #new :The channel has been renamed");
        this.fireLine(":irc.network 477 Kitteh #old :You need to be identified to a registered account to message this channel");
        this.fireLine(":irc.network 477 Kitteh #new :You need to be identified to a registered account to join this channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#new".equals(event.getChannelName()))));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(FailEvent.class));
    }

    /**
     * Tests FAIL for another command, or too short to have context, not
     * resolving a pending JOIN.
     */
    @Test
    public void testJoinFailureFailOtherCommand() {
        this.setUpSelf(false);
        this.setUpIntended("#old");
        this.setUpPending("#old");
        this.fireLine(":irc.network FAIL RENAME CANNOT_RENAME #old #new :The channel cannot be renamed");
        this.fireLine(":irc.network FAIL JOIN UNKNOWN_ERROR :Something went wrong");
        this.fireLine(":irc.network 477 Kitteh #old :You need to be identified to a registered account to join this channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#old".equals(event.getChannelName()))));
    }

    /**
     * Tests a failed JOIN for a channel that isn't intended, as sent raw,
     * being reported without removing anything from the intended channels.
     */
    @Test
    public void testJoinFailureRawJoin() {
        this.setUpSelf(false);
        this.setUpIntended();
        this.setUpPending("#raw");
        this.fireLine(":irc.network 403 Kitteh #raw :No such channel");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#raw".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.NO_SUCH_CHANNEL) && !event.isRemovedFromIntended())));
        Mockito.verify(this.client, Mockito.never()).removeIntendedChannel(Mockito.anyString());
    }

    /**
     * Tests 448 in reply to a JOIN firing an event and removing the channel
     * from the intended channels, and being ignored otherwise.
     */
    @Test
    public void testJoinFailureForbidden() {
        this.setUpSelf(false);
        this.setUpIntended("#Forbidden", "#other");
        this.setUpPending("#forbidden");
        this.fireLine(":irc.network 448 Kitteh #forbidden :Cannot join channel: Reserved for staff");
        this.fireLine(":irc.network 448 Kitteh #other :Cannot join channel: Reserved for staff");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelJoinFailureEvent.class, event -> "#forbidden".equals(event.getChannelName()) && (event.getReason() == ChannelJoinFailureEvent.Reason.FORBIDDEN_CHANNEL) && "Cannot join channel: Reserved for staff".equals(event.getMessage()) && event.isRemovedFromIntended())));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
        Mockito.verify(this.client, Mockito.times(1)).removeIntendedChannel("#forbidden");
    }

    /**
     * Tests an ambiguous numeric for a channel the client is in being
     * ignored even if a JOIN for it is pending, as servers don't reply to a
     * JOIN for a channel the client is already in.
     */
    @Test
    public void testJoinFailurePendingButTracked() {
        this.joinSelfDifferentCase();
        this.setUpPending("#meow");
        this.fireLine(":irc.network 477 Kitteh #meow :You need to be identified to a registered account to message this channel");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelJoinFailureEvent.class));
    }

    /**
     * Tests the client's own JOIN resolving the pending JOIN.
     */
    @Test
    public void testJoinResolvesPending() {
        this.joinSelfDifferentCase();
        Mockito.verify(this.client, Mockito.times(1)).resolvePendingJoin("#meow");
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

    private void joinSelfWho(boolean whox) {
        Mockito.when(this.serverInfo.hasWhoXSupport()).thenReturn(whox);
        Mockito.when(this.serverInfo.getChannelUserModes()).thenReturn(List.of(
                new DefaultChannelUserMode(this.client, 'o', '@'),
                new DefaultChannelUserMode(this.client, 'v', '+')));
        this.joinSelfDifferentCase();
    }

    /**
     * Tests own JOIN sending a WHOX query with KICL's token.
     */
    @Test
    public void testWhoXQueryOnJoin() {
        this.joinSelfWho(true);
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("WHO #meow %tcuhsnfar,333");
    }

    /**
     * Tests own JOIN with no-implicit-names relying on WHO, not sending NAMES.
     */
    @Test
    public void testNoImplicitNamesWithWho() {
        Mockito.when(this.capabilityManager.getCapability(CapabilityManager.Defaults.NO_IMPLICIT_NAMES)).thenReturn(Optional.of(Mockito.mock(CapabilityState.class)));
        this.joinSelfWho(false);
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("WHO #meow");
        Mockito.verify(this.client, Mockito.never()).sendRawLine("NAMES #meow");
    }

    /**
     * Tests own JOIN with no-implicit-names and no channel querying, sending NAMES.
     */
    @Test
    public void testNoImplicitNamesWithoutQuery() {
        Mockito.when(this.capabilityManager.getCapability(CapabilityManager.Defaults.NO_IMPLICIT_NAMES)).thenReturn(Optional.of(Mockito.mock(CapabilityState.class)));
        this.actorTracker.setQueryChannelInformation(false);
        this.joinSelfDifferentCase();
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("NAMES #meow");
        Mockito.verify(this.client, Mockito.never()).sendRawLine("MODE #meow");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own JOIN without no-implicit-names or channel querying, relying on the server's NAMES.
     */
    @Test
    public void testNoQueryWithoutNoImplicitNames() {
        this.actorTracker.setQueryChannelInformation(false);
        this.joinSelfDifferentCase();
        Mockito.verify(this.client, Mockito.never()).sendRawLine(Mockito.anyString());
    }

    /**
     * Tests own JOIN sending a plain WHO without WHOX.
     */
    @Test
    public void testWhoQueryOnJoin() {
        this.joinSelfWho(false);
        Mockito.verify(this.client, Mockito.times(1)).sendRawLine("WHO #meow");
    }

    /**
     * Tests RPL_WHOREPLY: realname without hopcount, away, oper and prefix flags.
     */
    @Test
    public void testWhoReply() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat G*@ :3 Cat Person");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertEquals("Cat Person", cat.getRealName().orElseThrow());
        Assertions.assertEquals("cat.test", cat.getHost());
        Assertions.assertEquals("irc.cat", cat.getServer().orElseThrow());
        Assertions.assertTrue(cat.isAway().orElseThrow());
        Assertions.assertEquals("*", cat.getOperatorInformation().orElseThrow());
        Channel channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertEquals('o', channel.getMember("Cat").orElseThrow().getModes().first().getChar());
        Assertions.assertTrue(channel.hasCompleteUserData());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getSource().size() == 2)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests H in the flags clearing a previously known away status.
     */
    @Test
    public void testWhoReplyHereClearsAway() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat G :0 Cat Person");
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        Assertions.assertFalse(this.actorTracker.getTrackedUser("Cat").orElseThrow().isAway().orElseThrow());
    }

    /**
     * Tests away-notify AWAY without a message clearing away status.
     */
    @Test
    public void testAwayNotifyBack() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Cat!~cat@cat.test AWAY :gone");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertTrue(cat.isAway().orElseThrow());
        Assertions.assertEquals("gone", cat.getAwayMessage().orElseThrow());
        this.fireLine(":Cat!~cat@cat.test AWAY");
        cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertFalse(cat.isAway().orElseThrow());
        Assertions.assertTrue(cat.getAwayMessage().isEmpty());
    }

    /**
     * Tests RPL_NOWAWAY and RPL_UNAWAY updating the client's own user.
     */
    @Test
    public void testOwnAwayNumerics() {
        this.joinSelfWho(false);
        Mockito.when(this.client.getNick()).thenReturn("Kitteh");
        this.fireLine(":irc.network 306 Kitteh :You have been marked as being away");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().isAway().orElseThrow());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAwayStatusChangeEvent.class, ClientAwayStatusChangeEvent::isNowAway)));

        // An echoed AWAY (e.g. Ergo) supplies the message, which a repeated 306 keeps
        this.fireLine(":Kitteh!kitteh@meow.test AWAY :gone");
        this.fireLine(":irc.network 306 Kitteh :You have been marked as being away");
        Assertions.assertEquals("gone", this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getAwayMessage().orElseThrow());

        this.fireLine(":irc.network 305 Kitteh :You are no longer marked as being away");
        User self = this.actorTracker.getTrackedUser("Kitteh").orElseThrow();
        Assertions.assertFalse(self.isAway().orElseThrow());
        Assertions.assertTrue(self.getAwayMessage().isEmpty());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ClientAwayStatusChangeEvent.class, e -> !e.isNowAway())));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a change to a user's information making snapshots of their
     * channels stale, so the channel's user is up to date.
     */
    @Test
    public void testChannelUserUpdatedOnAccountChange() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        Channel before = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertTrue(before.getUser("Cat").orElseThrow().getAccount().isEmpty());
        this.fireLine(":Cat!~cat@cat.test ACCOUNT catacct");
        Assertions.assertTrue(this.actorTracker.isStale(before));
        Channel after = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertEquals("catacct", after.getUser("Cat").orElseThrow().getAccount().orElseThrow());
        Assertions.assertFalse(after.getUser("Cat").orElseThrow().isStale());
    }

    /**
     * Tests a tracked user's snapshot only being stale after a change.
     */
    @Test
    public void testUserIsStale() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertFalse(this.actorTracker.isStale(cat));
        this.fireLine(":Cat!~cat@cat.test AWAY :gone");
        Assertions.assertTrue(this.actorTracker.isStale(cat));
        cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        this.fireLine(":Cat!~cat@cat.test NICK Dog");
        Assertions.assertTrue(this.actorTracker.isStale(cat));
    }

    /**
     * Tests getting a channel we aren't in, or being invited to one, not
     * making it tracked.
     */
    @Test
    public void testUnjoinedChannelNotTracked() {
        this.joinSelfWho(false);
        Assertions.assertTrue(this.actorTracker.getChannel("#phantom").isPresent());
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#phantom").isEmpty());
        this.fireLine(":irc.network 352 Kitteh #phantom ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh #phantom :End of WHO list");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
        this.fireLine(":Cat!~cat@cat.test INVITE Kitteh #invited");
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#invited").isEmpty());
        this.fireLine(":Cat!~cat@cat.test PRIVMSG #elsewhere :hi");
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#elsewhere").isEmpty());
        Assertions.assertEquals(1, this.actorTracker.getTrackedChannels().size());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
    }

    /**
     * Tests users only in a channel we PART being untracked, and users in
     * another channel staying tracked.
     */
    @Test
    public void testUsersUntrackedOnSelfPart() {
        this.joinSelfWho(false);
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #purr");
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #purr");
        this.fireLine(":Kitteh!kitteh@meow.test PART #meow");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
        Assertions.assertEquals(List.of("#purr"), List.copyOf(this.actorTracker.getTrackedUser("Dog").orElseThrow().getChannels()));
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").isPresent());
    }

    /**
     * Tests users only in a channel we're kicked from being untracked.
     */
    @Test
    public void testUsersUntrackedOnSelfKick() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test KICK #meow Kitteh :bye");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Dog").isEmpty());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").isPresent());
    }

    /**
     * Tests WHO and WHOX replies updating an already-tracked user's user and host.
     */
    @Test
    public void testWhoReplyUpdatesUserHost() {
        this.joinSelfWho(true);
        this.fireLine(":Cat!old@old.test JOIN #meow");
        this.fireLine(":irc.network 354 Kitteh 333 #meow new new.test irc.cat Cat H 0 :Cat");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertEquals("Cat!new@new.test", cat.getName());
        Assertions.assertEquals("new", cat.getUserString());
        Assertions.assertEquals("new.test", cat.getHost());
        this.fireLine(":irc.network 352 Kitteh #meow newer newer.test irc.cat Cat H :0 Cat");
        Assertions.assertEquals("Cat!newer@newer.test", this.actorTracker.getTrackedUser("Cat").orElseThrow().getName());
    }

    /**
     * Tests extended-join with account * clearing an already-known account.
     */
    @Test
    public void testExtendedJoinNoAccountClears() {
        this.joinSelfWho(false);
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #purr");
        this.fireLine(":Cat!~cat@cat.test JOIN #meow catacct :Cat Person");
        this.fireLine(":Cat!~cat@cat.test JOIN #purr catacct :Cat Person");
        Assertions.assertEquals("catacct", this.actorTracker.getTrackedUser("Cat").orElseThrow().getAccount().orElseThrow());
        this.fireLine(":Cat!~cat@cat.test PART #purr");
        this.fireLine(":Cat!~cat@cat.test JOIN #purr * :Cat Person");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().getAccount().isEmpty());
    }

    /**
     * Tests WHO replies without multi-prefix, which show only the highest
     * prefix, keeping known lower modes and dropping higher ones.
     */
    @Test
    public void testWhoReplyNoMultiPrefixKeepsLowerModes() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Kitteh!kitteh@meow.test MODE #meow +ov Cat Cat");
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H@ :0 Cat Person");
        Assertions.assertEquals("ov", this.userModes("Cat"));
        this.fireLine(":Kitteh!kitteh@meow.test MODE #meow -o Cat");
        Assertions.assertEquals("v", this.userModes("Cat"));
        // Op again, but voice removed while we weren't looking
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H+ :0 Cat Person");
        Assertions.assertEquals("v", this.userModes("Cat"));
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        Assertions.assertEquals("", this.userModes("Cat"));
    }

    /**
     * Tests WHO replies with multi-prefix replacing the known modes.
     */
    @Test
    public void testWhoReplyMultiPrefixReplacesModes() {
        this.joinSelfWho(false);
        Mockito.when(this.capabilityManager.getCapability(CapabilityManager.Defaults.MULTI_PREFIX)).thenReturn(Optional.of(Mockito.mock(CapabilityState.class)));
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Kitteh!kitteh@meow.test MODE #meow +ov Cat Cat");
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H@ :0 Cat Person");
        Assertions.assertEquals("o", this.userModes("Cat"));
    }

    private String userModes(String nick) {
        StringBuilder builder = new StringBuilder();
        this.actorTracker.getTrackedChannel("#meow").orElseThrow().getMember(nick).orElseThrow().getModes().forEach(mode -> builder.append(mode.getChar()));
        return builder.toString();
    }

    /**
     * Tests a WHO reply with * not replacing more detailed oper information.
     */
    @Test
    public void testWhoReplyKeepsOperString() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.actorTracker.setUserOperString("Cat", "is a Network Administrator");
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H* :0 Cat Person");
        Assertions.assertEquals("is a Network Administrator", this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation().orElseThrow());
    }

    /**
     * Tests RPL_WHOREPLY with a hopcount but no realname.
     */
    @Test
    public void testWhoReplyEmptyRealName() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0");
        Assertions.assertEquals("", this.actorTracker.getTrackedUser("Cat").orElseThrow().getRealName().orElseThrow());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests RPL_WHOSPCRPL with KICL's token.
     */
    @Test
    public void testWhoXReply() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat G+ catacct :Cat Person");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~dog dog.test irc.cat Dog H 0 :Dog Person");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertEquals("Cat Person", cat.getRealName().orElseThrow());
        Assertions.assertEquals("catacct", cat.getAccount().orElseThrow());
        Assertions.assertTrue(cat.isAway().orElseThrow());
        User dog = this.actorTracker.getTrackedUser("Dog").orElseThrow();
        Assertions.assertTrue(dog.getAccount().isEmpty());
        Assertions.assertFalse(dog.isAway().orElseThrow());
        Channel channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertEquals('v', channel.getMember("Cat").orElseThrow().getModes().first().getChar());
        Assertions.assertTrue(channel.getMember("Dog").orElseThrow().getModes().isEmpty());
        Assertions.assertTrue(channel.hasCompleteUserData());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getSource().size() == 3)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests WHO replies not building a channel snapshot per reply, which made
     * processing a channel's replies take time proportional to its size squared.
     */
    @Test
    public void testWhoXReplyNoChannelSnapshot() {
        this.actorTracker = Mockito.spy(new DefaultActorTracker(this.client));
        this.joinSelfWho(true);
        Mockito.clearInvocations(this.actorTracker);
        for (int i = 0; i < 10; i++) {
            this.fireLine(":irc.network 354 Kitteh 333 #meow ~u" + i + " h" + i + ".test irc.cat U" + i + " H 0 :U");
        }
        Mockito.verify(this.actorTracker, Mockito.never()).getTrackedChannel("#meow");
        Mockito.verify(this.actorTracker, Mockito.never()).getTrackedChannels();
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Assertions.assertEquals(11, this.actorTracker.getTrackedChannel("#meow").orElseThrow().getNicknames().size()); // Plus Kitteh
    }

    /**
     * Moves a tracked channel's last WHO time back, as if its WHO was sent
     * long after the channel was joined.
     */
    private void ageLastWho(String channelName) throws ReflectiveOperationException {
        this.ageLastWho(channelName, 20000);
    }

    private void ageLastWho(String channelName, long millis) throws ReflectiveOperationException {
        Field channels = DefaultActorTracker.class.getDeclaredField("trackedChannels");
        channels.setAccessible(true);
        Object channel = ((Map<?, ?>) channels.get(this.actorTracker)).get(channelName);
        Field lastWho = channel.getClass().getDeclaredField("lastWho");
        lastWho.setAccessible(true);
        lastWho.setLong(channel, System.currentTimeMillis() - millis);
    }

    /**
     * Tests the WHO retry giving up when the server never completes the list,
     * here because it drops the WHOX token.
     */
    @Test
    public void testWhoRetryGivesUp() throws ReflectiveOperationException {
        this.joinSelfWho(true);
        for (int i = 0; i < 5; i++) {
            this.fireLine(":irc.network 354 Kitteh #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
            this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
            this.ageLastWho("#meow", 120000);
            this.actorTracker.getTrackedChannel("#meow");
        }
        Mockito.verify(this.client, Mockito.times(4)).sendRawLineAvoidingDuplication("WHO #meow %tcuhsnfar,333");
        Assertions.assertFalse(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
    }

    /**
     * Tests the WHO retry delay doubling after each retry.
     */
    @Test
    public void testWhoRetryBackoff() throws ReflectiveOperationException {
        this.joinSelfWho(true);
        this.ageLastWho("#meow", 11000);
        this.actorTracker.getTrackedChannel("#meow");
        this.ageLastWho("#meow", 11000);
        this.actorTracker.getTrackedChannel("#meow");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineAvoidingDuplication("WHO #meow %tcuhsnfar,333");
        this.ageLastWho("#meow", 21000);
        this.actorTracker.getTrackedChannel("#meow");
        Mockito.verify(this.client, Mockito.times(2)).sendRawLineAvoidingDuplication("WHO #meow %tcuhsnfar,333");
    }

    /**
     * Tests a channel snapshot re-sending the WHO when its user list is still
     * incomplete long after the last WHO.
     */
    @Test
    public void testWhoRetryAfterTimeout() throws ReflectiveOperationException {
        this.joinSelfWho(true);
        this.ageLastWho("#meow");
        this.actorTracker.getTrackedChannel("#meow");
        this.actorTracker.getTrackedChannel("#meow");
        Mockito.verify(this.client, Mockito.times(1)).sendRawLineAvoidingDuplication("WHO #meow %tcuhsnfar,333");
    }

    /**
     * Tests replies to a WHO sent long after the join not causing the WHO to be
     * sent again, or a second ChannelUsersUpdatedEvent.
     */
    @Test
    public void testWhoReplyAfterDelayNoRetry() throws ReflectiveOperationException {
        this.joinSelfWho(true);
        this.ageLastWho("#meow");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat Person");
        this.actorTracker.getTrackedChannel("#meow");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        this.actorTracker.getTrackedChannel("#meow");
        Mockito.verify(this.client, Mockito.never()).sendRawLineAvoidingDuplication(Mockito.anyString());
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
    }

    /**
     * Tests a plain WHO reply also delaying the re-query.
     */
    @Test
    public void testWhoReplyAfterDelayNoRetryNoWhoX() throws ReflectiveOperationException {
        this.joinSelfWho(false);
        this.ageLastWho("#meow");
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.actorTracker.getTrackedChannel("#meow");
        Mockito.verify(this.client, Mockito.never()).sendRawLineAvoidingDuplication(Mockito.anyString());
    }

    /**
     * Tests RPL_WHOSPCRPL replies to a user's own WHOX queries being ignored, and
     * their RPL_ENDOFWHO not completing the channel's user list.
     */
    @Test
    public void testWhoXReplyOtherQuery() {
        this.joinSelfWho(true);
        // WHO #meow %cnf
        this.fireLine(":irc.network 354 Kitteh #meow Cat H@");
        // WHO #meow %cuihsnfar
        this.fireLine(":irc.network 354 Kitteh #meow ~cat 192.0.2.1 cat.test irc.cat Cat H catacct :Cat Person");
        // WHO #meow %tcuhsnfar,42
        this.fireLine(":irc.network 354 Kitteh 42 #meow ~cat cat.test irc.cat Cat H catacct :Cat Person");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("irc.cat").isEmpty());
        Assertions.assertFalse(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a too-short RPL_WHOSPCRPL with KICL's token being reported.
     */
    @Test
    public void testWhoXReplyTooShort() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow Cat H@");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "WHOX response too short")));
    }

    /**
     * Tests short RPL_WHOSPCRPL replies that start with KICL's token but aren't
     * about a tracked channel not being reported: replies to a user's query with
     * the same token and other fields, or with no token and a first field of 333.
     */
    @Test
    public void testWhoXReplyTooShortNotOurs() {
        this.joinSelfWho(true);
        // WHO Cat %tn,333
        this.fireLine(":irc.network 354 Kitteh 333 Cat");
        // WHO Cat %ur with username 333
        this.fireLine(":irc.network 354 Kitteh 333 :Cat Person");
        // WHO Cat %lnf with idle time 333
        this.fireLine(":irc.network 354 Kitteh 333 Cat H");
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests an RPL_WHOSPCRPL with KICL's token and an unrequested extra field
     * being reported rather than storing the wrong realname.
     */
    @Test
    public void testWhoXReplyTooLong() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H catacct extra :Cat Person");
        Mockito.verify(this.exceptionListener, Mockito.times(1)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "WHOX response too long")));
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
    }

    /**
     * Tests WHO replies for two channels interleaving.
     */
    @Test
    public void testWhoXReplyInterleaved() {
        this.joinSelfWho(true);
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #purr");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat");
        this.fireLine(":irc.network 354 Kitteh 333 #purr ~dog dog.test irc.cat Dog H 0 :Dog");
        this.fireLine(":irc.network 354 Kitteh 333 #MEOW ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        this.fireLine(":irc.network 315 Kitteh #purr :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getChannel().getName().equals("#meow") && (e.getSource().size() == 3))));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getChannel().getName().equals("#purr") && (e.getSource().size() == 2))));
    }

    /**
     * Tests a WHO reply without * clearing a previously known oper status.
     */
    @Test
    public void testWhoReplyClearsOper() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H*@ :0 Cat Person");
        Assertions.assertEquals("*", this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation().orElseThrow());
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H@ :0 Cat Person");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation().isEmpty());
        Assertions.assertEquals('o', this.actorTracker.getTrackedChannel("#meow").orElseThrow().getMember("Cat").orElseThrow().getModes().first().getChar());
    }

    /**
     * Tests WHO replies about a channel the client isn't in not tracking users
     * or firing ChannelUsersUpdatedEvent.
     */
    @Test
    public void testWhoReplyUntrackedChannel() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #other ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh #other :End of WHO list");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isEmpty());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests replies to WHO for a nick, naming a tracked channel, not being
     * included in that channel's next ChannelUsersUpdatedEvent.
     */
    @Test
    public void testWhoReplyNickQueryNotKept() {
        this.joinSelfWho(false);
        // WHO Cat
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh Cat :End of WHO list");
        // Still tracked from the reply itself
        Assertions.assertEquals("Cat Person", this.actorTracker.getTrackedUser("Cat").orElseThrow().getRealName().orElseThrow());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        // WHO #meow
        this.fireLine(":irc.network 352 Kitteh #meow ~kitteh meow.test irc.cat Kitteh H :0 Kitteh");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getSource().size() == 2)));
    }

    /**
     * Tests replies to a plain WHO for a nick, naming a tracked channel, not
     * being included in that channel's next ChannelUsersUpdatedEvent when the
     * server supports WHOX.
     */
    @Test
    public void testWhoXNickQueryNotKept() {
        this.joinSelfWho(true);
        // WHO Cat
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh Cat :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        // WHO #meow %tcuhsnfar,333
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getSource().size() == 2)));
    }

    /**
     * Tests replies to a plain WHO for a nick, naming a tracked channel, not
     * completing the channel's user list at the end of a user's WHOX query.
     */
    @Test
    public void testWhoXNickQueryThenUserWhoX() {
        this.joinSelfWho(true);
        // WHO Cat
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh Cat :End of WHO list");
        // WHO #meow %cnf
        this.fireLine(":irc.network 354 Kitteh #meow Cat H");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Assertions.assertFalse(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
    }

    /**
     * Tests WHOX replies collected before a reconnect, including ones processed
     * after the connection ended, not being used for a later RPL_ENDOFWHO.
     */
    @Test
    public void testWhoXReplyClearedOnReconnect() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat");
        this.eventManager.callEvent(new ClientConnectionClosedEvent(this.client, true, null, null));
        // The old connection's replies are still processed after it ends
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~dog dog.test irc.cat Dog H 0 :Dog");
        this.fireLine(":irc.network 001 Kitteh :Welcome to the IRC Network Kitteh");
        // End of someone else's WHOX query
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Assertions.assertFalse(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
    }

    /**
     * Tests WHOX replies collected before our own PART not being included in
     * the ChannelUsersUpdatedEvent after rejoining.
     */
    @Test
    public void testWhoXReplyDroppedOnPart() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":Kitteh!kitteh@meow.test PART #meow");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        this.fireLine(":Kitteh!kitteh@meow.test JOIN #meow");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        Mockito.verify(this.eventManager, Mockito.times(1)).callEvent(Mockito.argThat(this.match(ChannelUsersUpdatedEvent.class, e -> e.getSource().size() == 2)));
        Assertions.assertEquals(1, this.actorTracker.getTrackedChannel("#meow").orElseThrow().getNicknames().size());
    }

    /**
     * Tests WHOX replies collected before our own KICK, with the RPL_ENDOFWHO
     * arriving after rejoining, not completing the new channel's user list.
     */
    @Test
    public void testWhoXReplyDroppedOnKick() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~kitteh meow.test irc.cat Kitteh H 0 :Kitteh");
        this.fireLine(":Cat!~cat@cat.test KICK #meow Kitteh :bye");
        this.fireLine(":Kitteh!kitteh@meow.test JOIN #meow");
        // With WHOX, an RPL_ENDOFWHO without our replies isn't treated as completing our query
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        Mockito.verify(this.eventManager, Mockito.never()).callEvent(Mockito.any(ChannelUsersUpdatedEvent.class));
        Assertions.assertFalse(this.actorTracker.getTrackedChannel("#meow").orElseThrow().hasCompleteUserData());
    }

    /**
     * Tests WHO replies whose nick or user contain ! or @ being reported rather
     * than causing a ClassCastException.
     */
    @Test
    public void testWhoReplyInvalidUser() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow u h irc.cat Bad!nick H 0 :x");
        this.fireLine(":irc.network 352 Kitteh #meow u@x h irc.cat Bad2 H :0 x");
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat H 0 :Cat");
        Mockito.verify(this.exceptionListener, Mockito.times(2)).queue(Mockito.argThat(this.exception(KittehServerMessageException.class, "WHO response has an invalid nick, user or host")));
        Mockito.verify(this.exceptionListener, Mockito.times(2)).queue(Mockito.any());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").isPresent());
    }

    /**
     * Tests UnrealIRCd-style flags, with server-specific flags before * and the prefix.
     */
    @Test
    public void testWhoXReplyUnrealFlags() {
        this.joinSelfWho(true);
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat GrsB*@ catacct :Cat Person");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertTrue(cat.isAway().orElseThrow());
        Assertions.assertEquals("*", cat.getOperatorInformation().orElseThrow());
        Assertions.assertEquals('o', this.actorTracker.getTrackedChannel("#meow").orElseThrow().getMember("Cat").orElseThrow().getModes().first().getChar());
        this.fireLine(":irc.network 354 Kitteh 333 #meow ~cat cat.test irc.cat Cat Hrs@ catacct :Cat Person");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation().isEmpty());
    }

    /**
     * Tests members known only from NAMES being listed with their modes but
     * no user, and member lookup following the case mapping.
     */
    @Test
    public void testMembersFromNames() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 353 Kitteh = #meow :@Cat +Dog Kitteh");
        this.fireLine(":irc.network 366 Kitteh #meow :End of /NAMES list.");
        Channel channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertEquals(3, channel.getMembers().size());
        Channel.Member cat = channel.getMember("CAT").orElseThrow();
        Assertions.assertEquals("Cat", cat.getNick());
        Assertions.assertEquals('o', cat.getModes().first().getChar());
        Assertions.assertTrue(cat.getUser().isEmpty());
        Assertions.assertEquals('v', channel.getMember("dog").orElseThrow().getModes().first().getChar());
        Assertions.assertTrue(channel.getMember("Kitteh").orElseThrow().getUser().isPresent());
        Assertions.assertTrue(channel.getMember("Fish").isEmpty());
        Assertions.assertEquals(1, channel.getUsers().size());
        Assertions.assertTrue("Kitteh".equalsIgnoreCase(channel.getUsers().getFirst().getNick()));
        Assertions.assertEquals(3, channel.getNicknames().size());

        // WHO fills in the user
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H@ :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertEquals("cat.test", channel.getMember("Cat").orElseThrow().getUser().orElseThrow().getHost());
        Assertions.assertEquals("cat.test", channel.getUser("cat").orElseThrow().getHost());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a user's channel names comparing using the case mapping.
     */
    @Test
    public void testUserChannelsCaseInsensitive() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        Assertions.assertTrue(cat.getChannels().contains("#MEOW"));
        Assertions.assertThrows(UnsupportedOperationException.class, () -> cat.getChannels().add("#purr"));
    }

    /**
     * Tests away status being unknown for a joining user without away-notify.
     */
    @Test
    public void testAwayUnknownWithoutAwayNotify() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().isAway().isEmpty());
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().isAway().isEmpty());
    }

    /**
     * Tests a joining user being known to not be away with away-notify,
     * since an AWAY would follow the JOIN if they were, but not ourselves.
     */
    @Test
    public void testAwayKnownOnJoinWithAwayNotify() {
        Mockito.when(this.capabilityManager.getCapability(CapabilityManager.Defaults.AWAY_NOTIFY)).thenReturn(Optional.of(Mockito.mock(CapabilityState.class)));
        this.joinSelfWho(false);
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().isAway().isEmpty());
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        Assertions.assertEquals(Optional.of(false), this.actorTracker.getTrackedUser("Cat").orElseThrow().isAway());
        Mockito.verify(this.eventManager).callEvent(Mockito.argThat(this.match(ChannelJoinEvent.class, e -> e.getUser().isAway().equals(Optional.of(false)))));
        this.fireLine(":Cat!~cat@cat.test AWAY :gone");
        Assertions.assertEquals(Optional.of(true), this.actorTracker.getTrackedUser("Cat").orElseThrow().isAway());
    }

    /**
     * Tests away status from WHO not being replaced when the user joins
     * another channel with away-notify.
     */
    @Test
    public void testAwayKeptOnSecondJoinWithAwayNotify() {
        Mockito.when(this.capabilityManager.getCapability(CapabilityManager.Defaults.AWAY_NOTIFY)).thenReturn(Optional.of(Mockito.mock(CapabilityState.class)));
        this.joinSelfWho(false);
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat G :0 Cat Person");
        this.fireLine(":irc.network 315 Kitteh #meow :End of WHO list");
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #purr");
        this.fireLine(":Cat!~cat@cat.test JOIN #purr");
        Assertions.assertEquals(Optional.of(true), this.actorTracker.getTrackedUser("Cat").orElseThrow().isAway());
    }

    /**
     * Tests a channel snapshot recording whether the client was in it.
     */
    @Test
    public void testChannelIsJoined() {
        this.joinSelfDifferentCase();
        Channel joined = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertTrue(joined.isJoined());
        this.fireLine(":kitteh!kitteh@meow.test PART #meow :bye");
        Assertions.assertTrue(joined.isJoined()); // Snapshots don't change
        Assertions.assertTrue(joined.isStale());
        Channel parted = this.actorTracker.getChannel("#meow").orElseThrow();
        Assertions.assertFalse(parted.isJoined());
        Assertions.assertTrue(parted.getMembers().isEmpty());
    }

    private void stubGetUserById() {
        Mockito.when(this.client.getUser(Mockito.any(User.Id.class))).thenAnswer(invocation -> this.actorTracker.getTrackedUser(invocation.<User.Id>getArgument(0)));
    }

    /**
     * Tests a user's Id staying the same across a nick change, and
     * getLatest following it rather than the old nick's new owner.
     */
    @Test
    public void testUserIdFollowsNickChange() {
        this.stubGetUserById();
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        User.Id catId = cat.getId().orElseThrow();
        User.Id dogId = this.actorTracker.getTrackedUser("Dog").orElseThrow().getId().orElseThrow();
        Assertions.assertNotEquals(catId, dogId);

        this.fireLine(":Cat!~cat@cat.test NICK Tiger");
        Assertions.assertEquals(catId, this.actorTracker.getTrackedUser("Tiger").orElseThrow().getId().orElseThrow());
        Mockito.verify(this.eventManager).callEvent(Mockito.argThat(this.match(UserNickChangeEvent.class,
                e -> e.getOldUser().getId().equals(Optional.of(catId)) && e.getNewUser().getId().equals(Optional.of(catId)))));
        Assertions.assertEquals("Tiger", cat.getLatest().orElseThrow().getNick());

        this.fireLine(":Dog!~dog@dog.test NICK Cat");
        Assertions.assertEquals(dogId, this.actorTracker.getTrackedUser("Cat").orElseThrow().getId().orElseThrow());
        Assertions.assertEquals("Tiger", cat.getLatest().orElseThrow().getNick());
        Assertions.assertEquals("Tiger", this.actorTracker.getTrackedUser(catId).orElseThrow().getNick());
        Assertions.assertTrue(this.actorTracker.getChannel("#meow").orElseThrow().getMember("Tiger").orElseThrow().getUser().orElseThrow().getId().equals(Optional.of(catId)));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a user's Id ending when they stop being tracked, and their
     * return getting a new one.
     */
    @Test
    public void testUserIdEndsWhenUntracked() {
        this.stubGetUserById();
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        User cat = this.actorTracker.getTrackedUser("Cat").orElseThrow();
        User.Id catId = cat.getId().orElseThrow();
        this.fireLine(":Cat!~cat@cat.test PART #meow");
        Assertions.assertTrue(this.actorTracker.getTrackedUser(catId).isEmpty());
        Assertions.assertTrue(cat.getLatest().isEmpty());

        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        User.Id rejoined = this.actorTracker.getTrackedUser("Cat").orElseThrow().getId().orElseThrow();
        Assertions.assertNotEquals(catId, rejoined);
        Assertions.assertTrue(cat.getLatest().isEmpty());

        this.fireLine(":Cat!~cat@cat.test QUIT :bye");
        Assertions.assertTrue(this.actorTracker.getTrackedUser(rejoined).isEmpty());

        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        User.Id dogId = this.actorTracker.getTrackedUser("Dog").orElseThrow().getId().orElseThrow();
        User.Id selfId = this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getId().orElseThrow();
        this.actorTracker.reset();
        Assertions.assertTrue(this.actorTracker.getTrackedUser(dogId).isEmpty());
        Assertions.assertTrue(this.actorTracker.getTrackedUser(selfId).isEmpty());
    }

    /**
     * Tests users that aren't tracked having no Id.
     */
    @Test
    public void testUntrackedUserHasNoId() {
        this.joinSelfWho(false);
        User fish = (User) this.actorTracker.getActor("Fish!~fish@fish.test");
        Assertions.assertTrue(fish.getId().isEmpty());
        Assertions.assertTrue(fish.getLatest().isEmpty());
    }

    /**
     * Tests WHOIS data carrying the Id of a tracked user only.
     */
    @Test
    public void testWhoisUserId() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        User.Id catId = this.actorTracker.getTrackedUser("Cat").orElseThrow().getId().orElseThrow();
        this.fireLine(":irc.network 311 Kitteh Cat ~cat cat.test * :Cat Person");
        this.fireLine(":irc.network 318 Kitteh Cat :End of /WHOIS list.");
        this.fireLine(":irc.network 311 Kitteh Fish ~fish fish.test * :Fish Person");
        this.fireLine(":irc.network 318 Kitteh Fish :End of /WHOIS list.");
        Mockito.verify(this.eventManager).callEvent(Mockito.argThat(this.match(WhoisEvent.class,
                e -> e.getWhoisData().getNick().equals("Cat") && e.getWhoisData().getId().equals(Optional.of(catId)))));
        Mockito.verify(this.eventManager).callEvent(Mockito.argThat(this.match(WhoisEvent.class,
                e -> e.getWhoisData().getNick().equals("Fish") && e.getWhoisData().getId().isEmpty())));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 311 with no real name still providing user and host.
     */
    @Test
    public void testWhoisUserNoRealName() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 311 Kitteh Cat ~cat cat.test *");
        this.fireLine(":irc.network 318 Kitteh Cat :End of /WHOIS list.");
        Mockito.verify(this.eventManager).callEvent(Mockito.argThat(this.match(WhoisEvent.class,
                e -> e.getWhoisData().getUserString().equals("~cat") && e.getWhoisData().getHost().equals("cat.test")
                        && e.getWhoisData().getRealName().isEmpty())));
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests WHOIS setting a tracked user's oper information from 313, a
     * later WHO * not replacing it, and a WHOIS without 313 clearing it.
     */
    @Test
    public void testWhoisOperTracked() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":irc.network 311 Kitteh Cat ~cat cat.test * :Cat Person");
        this.fireLine(":irc.network 313 Kitteh Cat :is a Network Administrator");
        this.fireLine(":irc.network 318 Kitteh Cat :End of /WHOIS list.");
        Assertions.assertEquals(Optional.of("is a Network Administrator"), this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation());
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H* :0 Cat Person");
        Assertions.assertEquals(Optional.of("is a Network Administrator"), this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation());
        this.fireLine(":irc.network 311 Kitteh Cat ~cat cat.test * :Cat Person");
        this.fireLine(":irc.network 318 Kitteh Cat :End of /WHOIS list.");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().getOperatorInformation().isEmpty());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests 381 marking the client's own user as an operator.
     */
    @Test
    public void testYoureOper() {
        this.setUpSelf(true);
        this.fireLine(":irc.network 381 Kitteh :You are now an IRC operator");
        Assertions.assertEquals(Optional.of("*"), this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests own user MODE +o/-o setting and clearing own oper information,
     * keeping WHOIS details on +o, and another user's MODE being ignored.
     */
    @Test
    public void testSelfUserModeOper() {
        this.setUpSelf(true);
        this.actorTracker.setUserOperString("Kitteh", "is an IRC Operator");
        this.fireLine(":Kitteh MODE Kitteh :+o");
        Assertions.assertEquals(Optional.of("is an IRC Operator"), this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation());
        this.fireLine(":Kitteh MODE Kitteh :-o");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation().isEmpty());
        this.fireLine(":Kitteh MODE Kitteh :+io");
        Assertions.assertEquals(Optional.of("*"), this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation());
        this.fireLine(":Kitteh MODE Kitteh :+i");
        Assertions.assertEquals(Optional.of("*"), this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests RPL_UMODEIS setting and clearing own oper information.
     */
    @Test
    public void testUserModeIsOper() {
        this.setUpSelf(true);
        this.fireLine(":irc.network 221 Kitteh +io");
        Assertions.assertEquals(Optional.of("*"), this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation());
        this.fireLine(":irc.network 221 Kitteh +i");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Kitteh").orElseThrow().getOperatorInformation().isEmpty());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a user's change rebuilding only their member in the next
     * channel snapshot, reusing the other members.
     */
    @Test
    public void testUnchangedMembersReused() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        Channel before = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        this.fireLine(":Cat!~cat@cat.test AWAY :gone");
        Channel after = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertNotSame(before, after);
        Assertions.assertSame(before.getMember("Dog").orElseThrow(), after.getMember("Dog").orElseThrow());
        Assertions.assertNotSame(before.getMember("Cat").orElseThrow(), after.getMember("Cat").orElseThrow());
        Assertions.assertTrue(before.getMember("Cat").orElseThrow().getUser().orElseThrow().isAway().isEmpty());
        Assertions.assertEquals(Optional.of(true), after.getMember("Cat").orElseThrow().getUser().orElseThrow().isAway());
    }

    /**
     * Tests members staying findable when one leaves from the middle of
     * the list, and after a nick change, with modes kept.
     */
    @Test
    public void testMemberRemovalAndRename() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        this.fireLine(":Dog!~dog@dog.test JOIN #meow");
        this.fireLine(":Fish!~fish@fish.test JOIN #meow");
        this.fireLine(":Op!op@meow.test MODE #meow +v Fish");
        this.actorTracker.getTrackedChannel("#meow").orElseThrow(); // Build, so members are cached
        this.fireLine(":Cat!~cat@cat.test PART #meow");
        Channel channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertTrue(channel.getMember("Cat").isEmpty());
        Assertions.assertEquals(3, channel.getMembers().size());
        Assertions.assertEquals('v', channel.getMember("FISH").orElseThrow().getModes().first().getChar());
        Assertions.assertEquals("Dog", channel.getMember("dog").orElseThrow().getNick());

        this.fireLine(":Fish!~fish@fish.test NICK Shark");
        channel = this.actorTracker.getTrackedChannel("#meow").orElseThrow();
        Assertions.assertTrue(channel.getMember("Fish").isEmpty());
        Channel.Member shark = channel.getMember("shark").orElseThrow();
        Assertions.assertEquals("Shark", shark.getNick());
        Assertions.assertEquals('v', shark.getModes().first().getChar());
        Assertions.assertEquals("Shark", shark.getUser().orElseThrow().getNick());
        Assertions.assertEquals(List.of("#meow"), List.copyOf(this.actorTracker.getTrackedUser("Shark").orElseThrow().getChannels()));
        Assertions.assertEquals(3, channel.getMembers().size());
        Mockito.verify(this.exceptionListener, Mockito.never()).queue(Mockito.any());
    }

    /**
     * Tests a NAMES reply listing a user already tracked from another
     * channel updating their channels.
     */
    @Test
    public void testNamesUpdatesTrackedUserChannels() {
        this.joinSelfWho(false);
        this.fireLine(":Cat!~cat@cat.test JOIN #meow");
        Assertions.assertFalse(this.actorTracker.getTrackedUser("Cat").orElseThrow().getChannels().contains("#purr"));
        this.fireLine(":KITTEH!kitteh@meow.test JOIN #purr");
        this.fireLine(":irc.network 353 Kitteh = #purr :Kitteh @Cat");
        this.fireLine(":irc.network 366 Kitteh #purr :End of /NAMES list.");
        Assertions.assertTrue(this.actorTracker.getTrackedUser("Cat").orElseThrow().getChannels().contains("#purr"));
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#purr").orElseThrow().getMember("Cat").orElseThrow().getUser().isPresent());
    }

    /**
     * Tests a member known only from NAMES getting their user once tracked.
     */
    @Test
    public void testMemberGetsUserWhenTracked() {
        this.joinSelfWho(false);
        this.fireLine(":irc.network 353 Kitteh = #meow :Kitteh Cat");
        Assertions.assertTrue(this.actorTracker.getTrackedChannel("#meow").orElseThrow().getMember("Cat").orElseThrow().getUser().isEmpty());
        this.fireLine(":irc.network 352 Kitteh #meow ~cat cat.test irc.cat Cat H :0 Cat Person");
        Assertions.assertEquals("cat.test", this.actorTracker.getTrackedChannel("#meow").orElseThrow().getMember("Cat").orElseThrow().getUser().orElseThrow().getHost());
    }
}
