/*
 * * Copyright (C) 2013-2026 Matt Baxter https://kitteh.org
 *
 * Permission is hereby granted, free of charge, to any person
 * obtaining a copy of this software and associated documentation
 * files (the "Software"), to deal in the Software without
 * restriction, including without limitation the rights to use, copy,
 * modify, merge, publish, distribute, sublicense, and/or sell copies
 * of the Software, and to permit persons to whom the Software is
 * furnished to do so, subject to the following conditions:
 *
 * The above copyright notice and this permission notice shall be
 * included in all copies or substantial portions of the Software.
 *
 * THE SOFTWARE IS PROVIDED "AS IS", WITHOUT WARRANTY OF ANY KIND,
 * EXPRESS OR IMPLIED, INCLUDING BUT NOT LIMITED TO THE WARRANTIES OF
 * MERCHANTABILITY, FITNESS FOR A PARTICULAR PURPOSE AND
 * NONINFRINGEMENT. IN NO EVENT SHALL THE AUTHORS OR COPYRIGHT HOLDERS
 * BE LIABLE FOR ANY CLAIM, DAMAGES OR OTHER LIABILITY, WHETHER IN AN
 * ACTION OF CONTRACT, TORT OR OTHERWISE, ARISING FROM, OUT OF OR IN
 * CONNECTION WITH THE SOFTWARE OR THE USE OR OTHER DEALINGS IN THE
 * SOFTWARE.
 */
package org.kitteh.irc.client.library.defaults;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.command.AwayCommand;
import org.kitteh.irc.client.library.command.CapabilityRequestCommand;
import org.kitteh.irc.client.library.command.ChannelModeCommand;
import org.kitteh.irc.client.library.command.KickCommand;
import org.kitteh.irc.client.library.command.MonitorCommand;
import org.kitteh.irc.client.library.command.OperCommand;
import org.kitteh.irc.client.library.command.SetNameCommand;
import org.kitteh.irc.client.library.command.TopicCommand;
import org.kitteh.irc.client.library.command.WallopsCommand;
import org.kitteh.irc.client.library.command.WhoisCommand;
import org.kitteh.irc.client.library.defaults.element.DefaultServerMessage;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultModeStatusList;
import org.kitteh.irc.client.library.defaults.feature.SimpleDefaultMessageMap;
import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.MessageTag;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ModeStatus;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.element.mode.UserMode;
import org.kitteh.irc.client.library.event.batch.ClientBatchEndEvent;
import org.kitteh.irc.client.library.event.batch.ClientBatchMessageEvent;
import org.kitteh.irc.client.library.event.batch.ClientBatchStartEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveCommandEvent;
import org.kitteh.irc.client.library.event.client.ClientReceiveNumericEvent;
import org.kitteh.irc.client.library.event.helper.ClientReceiveServerMessageEvent;
import org.kitteh.irc.client.library.exception.KittehNagException;
import org.kitteh.irc.client.library.exception.KittehServerMessageException;
import org.kitteh.irc.client.library.feature.ActorTracker;
import org.kitteh.irc.client.library.feature.AuthManager;
import org.kitteh.irc.client.library.feature.CapabilityManager;
import org.kitteh.irc.client.library.feature.EventListenerSupplier;
import org.kitteh.irc.client.library.feature.EventManager;
import org.kitteh.irc.client.library.feature.ISupportManager;
import org.kitteh.irc.client.library.feature.MessageTagManager;
import org.kitteh.irc.client.library.feature.ServerInfo;
import org.kitteh.irc.client.library.feature.defaultmessage.DefaultMessageMap;
import org.kitteh.irc.client.library.feature.defaultmessage.DefaultMessageType;
import org.kitteh.irc.client.library.feature.network.ClientConnection;
import org.kitteh.irc.client.library.feature.network.NetworkHandler;
import org.kitteh.irc.client.library.feature.network.ProxyType;
import org.kitteh.irc.client.library.feature.sending.MessageSendingQueue;
import org.kitteh.irc.client.library.feature.sending.QueueProcessingThreadSender;
import org.kitteh.irc.client.library.feature.sts.MemoryStsMachine;
import org.kitteh.irc.client.library.feature.sts.StsHandler;
import org.kitteh.irc.client.library.feature.sts.StsMachine;
import org.kitteh.irc.client.library.feature.sts.StsStorageManager;
import org.kitteh.irc.client.library.util.BatchReferenceTag;
import org.kitteh.irc.client.library.util.CIKeyMap;
import org.kitteh.irc.client.library.util.CISet;
import org.kitteh.irc.client.library.util.CtcpUtil;
import org.kitteh.irc.client.library.util.Cutter;
import org.kitteh.irc.client.library.util.HostWithPort;
import org.kitteh.irc.client.library.util.Listener;
import org.kitteh.irc.client.library.util.Pair;
import org.kitteh.irc.client.library.util.QueueProcessingThread;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import javax.net.ssl.TrustManagerFactory;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * Default implementation of {@link Client}.
 */
public class DefaultClient implements Client.WithManagement {
    private final class ClientCommands implements Commands {
        @Override
        public @NonNull AwayCommand away() {
            return new AwayCommand(DefaultClient.this);
        }

        @Override
        public @NonNull CapabilityRequestCommand capabilityRequest() {
            return new CapabilityRequestCommand(DefaultClient.this);
        }

        @Override
        public @NonNull ChannelModeCommand mode(@NonNull Channel channel) {
            Sanity.nullCheck(channel, "Channel");
            Sanity.truthiness(DefaultClient.this == channel.getClient(), "Client mismatch");
            return new ChannelModeCommand(DefaultClient.this, channel.getMessagingName());
        }

        @Override
        public @NonNull KickCommand kick(@NonNull Channel channel) {
            Sanity.nullCheck(channel, "Channel");
            Sanity.truthiness(DefaultClient.this == channel.getClient(), "Client mismatch");
            return new KickCommand(DefaultClient.this, channel.getMessagingName());
        }

        @Override
        public @NonNull MonitorCommand monitor() {
            return new MonitorCommand(DefaultClient.this);
        }

        @Override
        public @NonNull OperCommand oper() {
            return new OperCommand(DefaultClient.this);
        }

        @Override
        public @NonNull SetNameCommand setName() {
            return new SetNameCommand(DefaultClient.this);
        }

        @Override
        public @NonNull TopicCommand topic(@NonNull Channel channel) {
            Sanity.nullCheck(channel, "Channel");
            Sanity.truthiness(DefaultClient.this == channel.getClient(), "Client mismatch");
            return new TopicCommand(DefaultClient.this, channel.getMessagingName());
        }

        @Override
        public @NonNull WallopsCommand wallops() {
            return new WallopsCommand(DefaultClient.this);
        }

        @Override
        public @NonNull WhoisCommand whois() {
            return new WhoisCommand(DefaultClient.this);
        }
    }

    private final class InputProcessor extends QueueProcessingThread<HandledInput> {
        private InputProcessor() {
            super("KICL Input Processor (" + DefaultClient.this.getName() + ')');
        }

        @Override
        protected void processElement(@NonNull HandledInput element) {
            try {
                switch (element) {
                    case ResetInput() -> DefaultClient.this.handleReset();
                    case ExceptionalInput(Supplier<Exception> supplier) -> DefaultClient.this.exceptionListener.queue(supplier.get());
                    case ParsedInput input -> DefaultClient.this.handleLine(input);
                }
            } catch (final Exception thrown) {
                DefaultClient.this.exceptionListener.queue(thrown);
            }
        }
    }

    private sealed interface HandledInput permits ParsedInput, ExceptionalInput, ResetInput {
    }

    private record ResetInput() implements HandledInput {
        static final ResetInput RESET = new ResetInput();
    }

    private record ParsedInput(String line, String tags, String source, String commandAndParameters) implements HandledInput {
    }

    private record ExceptionalInput(Supplier<Exception> supplier) implements HandledInput {
    }

    private final String[] pingPurr = new String[]{"MEOW", "MEOW!", "PURR", "PURRRRRRR", "MEOWMEOW", ":3", "HISS"};
    private int pingPurrCount;

    private final HashMap<String, BatchReferenceTag> batchHold = new HashMap<>();
    private final HashMap<String, BatchReferenceTag> nestedBatchHold = new HashMap<>();
    private final InputProcessor processor;
    private volatile ServerInfo.WithManagement serverInfo;

    private String goalNick;
    private volatile String currentNick;
    private volatile @Nullable String account;
    private String requestedNick;

    private final Set<String> channelsIntended = new CISet(this);
    private final Map<String, String> channelKeys = new CIKeyMap<>(this);
    private final PendingJoins pendingJoins = new PendingJoins(this);

    private NetworkHandler networkHandler;
    private volatile ClientConnection connection;

    private Cutter messageCutter = new Cutter.DefaultWordCutter();

    private AuthManager authManager;
    private CapabilityManager.WithManagement capabilityManager;
    private EventManager eventManager;
    private ISupportManager iSupportManager;
    private MessageTagManager messageTagManager;
    private ActorTracker actorTracker;

    private final Listener<Exception> exceptionListener;
    private final Listener<String> inputListener;
    private final Listener<String> outputListener;

    private DefaultMessageMap defaultMessageMap;

    private volatile @Nullable Map<Character, ModeStatus<UserMode>> userModes;
    private StsMachine stsMachine;

    private final ClientCommands commands = new ClientCommands();

    private final MessageSendingQueue messageSendingImmediate;
    private MessageSendingQueue messageSendingScheduled;
    private final Object messageSendingLock = new Object();
    private final Object connectLock = new Object();
    private volatile boolean isSending = false;
    private String lastSentUser;

    private final String name;
    private final InetSocketAddress bindAddress;
    private volatile HostWithPort serverAddress;
    private final HostWithPort proxyAddress;
    private final ProxyType proxyType;
    private final String serverPassword;
    private final String userString;
    private volatile String realName;
    private final boolean botModeRequested;
    private volatile boolean autoJoinChannels;
    private final boolean secure;
    private final Path secureKeyCertChain;
    private final Path secureKey;
    private final String secureKeyPassword;
    private final TrustManagerFactory secureTrustManagerFactory;
    private final boolean secureHostnameVerification;
    private final StsStorageManager stsStorageManager;
    private final String webircHost;
    private final InetAddress webircIP;
    private final String webircPassword;
    private final String webircGateway;
    private Function<Client.WithManagement, ? extends MessageSendingQueue> messageSendingQueueSupplier;
    private final Function<Client.WithManagement, ? extends ServerInfo.WithManagement> serverInfoSupplier;

    /**
     * Creates a new default client.
     *
     * @param builder builder
     */
    DefaultClient(DefaultBuilder builder) {
        this.processor = new InputProcessor();
        this.messageSendingImmediate = new QueueProcessingThreadSender(this, "Immediate");

        this.name = builder.name;

        this.networkHandler = builder.networkHandler;
        this.serverAddress = builder.serverHostWithPort;
        this.serverPassword = builder.serverPassword;
        this.bindAddress = builder.getInetSocketAddress(builder.bindHost, builder.bindPort);
        this.proxyAddress = ((builder.proxyHost != null) && (builder.proxyPort > 0)) ? HostWithPort.of(builder.proxyHost, builder.proxyPort) : null;
        this.proxyType = builder.proxyType;

        this.currentNick = this.requestedNick = this.goalNick = builder.nick;
        this.userString = builder.userString;
        this.realName = builder.realName;
        this.botModeRequested = builder.bot;
        this.autoJoinChannels = builder.autoJoinChannels;

        this.defaultMessageMap = (builder.defaultMessageMap == null) ? new SimpleDefaultMessageMap() : builder.defaultMessageMap;

        this.messageSendingQueueSupplier = builder.messageSendingQueue;

        this.serverInfoSupplier = builder.serverInfo;

        this.exceptionListener = new Listener<>(this, builder.exceptionListener);
        this.inputListener = new Listener<>(this, builder.inputListener);
        this.outputListener = new Listener<>(this, builder.outputListener);

        this.secure = builder.secure;
        this.secureKeyCertChain = builder.secureKeyCertChain;
        this.secureKey = builder.secureKey;
        this.secureKeyPassword = builder.secureKeyPassword;
        this.secureTrustManagerFactory = builder.secureTrustManagerFactory;
        this.secureHostnameVerification = builder.secureHostnameVerification;
        this.stsStorageManager = builder.stsStorageManager;

        this.webircHost = builder.webircHost;
        this.webircIP = builder.webircIP;
        this.webircPassword = builder.webircPassword;
        this.webircGateway = builder.webircGateway;
    }

    /**
     * Call initialization methods that require a fully constructed Client.
     *
     * @param builder builder, same as sent to constructor
     */
    void initialize(@NonNull DefaultBuilder builder) {
        this.actorTracker = builder.actorTracker.apply(this);
        this.authManager = builder.authManager.apply(this);
        this.capabilityManager = builder.capabilityManager.apply(this);
        this.eventManager = builder.eventManager.apply(this);
        this.messageTagManager = builder.messageTagManager.apply(this);
        this.iSupportManager = builder.iSupportManager.apply(this);
        this.serverInfo = this.serverInfoSupplier.apply(this);
        for (EventListenerSupplier eventListenerSupplier : builder.eventListeners) {
            this.eventManager.registerEventListener(eventListenerSupplier.getConstructingFunction().apply(this));
        }
        if (this.stsStorageManager != null) {
            this.configureSts();
        } else if (!this.isSecureConnection()) {
            this.exceptionListener.queue(new KittehNagException(
                    "Connection is insecure. If the server does not support TLS, consider enabling STS support to " +
                            "facilitate automatic TLS upgrades when it does."
            ));
        }

        this.messageSendingScheduled = this.getMessageSendingQueueSupplier().apply(this);
    }

    private void configureSts() {
        this.stsMachine = new MemoryStsMachine(this.stsStorageManager, this);
        this.eventManager.registerEventListener(new StsHandler(this.stsMachine, this));
    }

    @Override
    public void addChannel(@NonNull String... channels) {
        Sanity.nullCheck(channels, "Channels");
        Sanity.truthiness(channels.length > 0, "Channels cannot be empty array");
        for (String channelName : channels) {
            Sanity.truthiness(this.serverInfo.isValidChannel(channelName), "Invalid channel name " + channelName);
        }
        for (String channelName : channels) {
            this.channelsIntended.add(channelName);
            this.channelKeys.remove(channelName);
            this.queueJoin(channelName);
        }
    }

    @Override
    public void addKeyProtectedChannel(@NonNull String channel, @NonNull String key) {
        Sanity.nullCheck(channel, "Channel");
        Sanity.nullCheck(key, "Key");
        Sanity.truthiness(this.serverInfo.isValidChannel(channel), "Invalid channel name " + channel);
        this.channelsIntended.add(channel);
        this.channelKeys.put(channel, key);
        this.queueJoin(channel);
    }

    @SuppressWarnings({"unchecked", "varargs"})
    @Override
    public void addKeyProtectedChannel(@NonNull Pair<String, String>... channelsAndKeys) {
        Sanity.nullCheck(channelsAndKeys, "Channel/key pairs");
        Sanity.truthiness(channelsAndKeys.length > 0, "Channel/key pairs cannot be empty array");
        for (Pair<String, String> channelAndKey : channelsAndKeys) {
            String channelName = channelAndKey.getLeft();
            Sanity.nullCheck(channelName, "Channel/key pair channel name");
            Sanity.truthiness(this.serverInfo.isValidChannel(channelName), "Channel/key pairs cannot contain invalid channel name " + channelName);
        }
        for (Pair<String, String> channelAndKey : channelsAndKeys) {
            String channelName = channelAndKey.getLeft();
            this.channelsIntended.add(channelName);
            if (channelAndKey.getRight() == null) {
                this.channelKeys.remove(channelName);
            } else {
                this.channelKeys.put(channelName, channelAndKey.getRight());
            }
            this.queueJoin(channelName);
        }
    }

    // With auto-join disabled, channels added before registration completes wait for joinIntendedChannels
    private void queueJoin(@NonNull String channel) {
        synchronized (this.messageSendingLock) {
            if (this.autoJoinChannels || this.isSending) {
                this.sendRawLine(this.getJoinLine(channel));
            }
        }
    }

    @Override
    public boolean isAutoJoinChannels() {
        return this.autoJoinChannels;
    }

    @Override
    public void setAutoJoinChannels(boolean autoJoin) {
        this.autoJoinChannels = autoJoin;
    }

    @Override
    public void joinIntendedChannels() {
        for (String channel : this.channelsIntended) {
            if (this.actorTracker.getTrackedChannel(channel).isEmpty()) {
                this.sendRawLineAvoidingDuplication(this.getJoinLine(channel));
            }
        }
    }

    private @NonNull String getJoinLine(@NonNull String channel) {
        String key = this.channelKeys.get(channel);
        return "JOIN " + channel + ((key == null) ? "" : (' ' + key));
    }

    @Override
    public @NonNull Optional<String> getAccount() {
        return Optional.ofNullable(this.account);
    }

    @Override
    public void setAccount(@Nullable String account) {
        this.account = account;
    }

    @Override
    public @NonNull AuthManager getAuthManager() {
        return this.authManager;
    }

    @Override
    public @NonNull InetSocketAddress getBindAddress() {
        return this.bindAddress;
    }

    @Override
    public CapabilityManager.@NonNull WithManagement getCapabilityManager() {
        return this.capabilityManager;
    }

    @Override
    public @NonNull Optional<Channel> getChannel(@NonNull String name) {
        return this.actorTracker.getTrackedChannel(Sanity.nullCheck(name, "Channel name"));
    }

    @Override
    public @NonNull Set<Channel> getChannels() {
        return this.actorTracker.getTrackedChannels();
    }

    @Override
    public @NonNull Set<Channel> getChannels(@NonNull Collection<String> channels) {
        return Sanity.nullCheck(channels, "Channels collection").stream()
                .filter(Objects::nonNull)
                .map(this.actorTracker::getTrackedChannel)
                .flatMap(Optional::stream)
                .collect(Collectors.toSet());
    }

    @Override
    public @NonNull DefaultMessageMap getDefaultMessageMap() {
        return this.defaultMessageMap;
    }

    @Override
    public @NonNull EventManager getEventManager() {
        return this.eventManager;
    }

    @Override
    public @NonNull Listener<Exception> getExceptionListener() {
        return this.exceptionListener;
    }

    @Override
    public @NonNull String getIntendedNick() {
        return this.goalNick;
    }

    @Override
    public @NonNull ISupportManager getISupportManager() {
        return this.iSupportManager;
    }

    @Override
    public @NonNull Optional<StsMachine> getStsMachine() {
        return Optional.ofNullable(this.stsMachine);
    }

    @Override
    public @NonNull Cutter getMessageCutter() {
        return this.messageCutter;
    }

    @Override
    public @NonNull Function<Client.WithManagement, ? extends MessageSendingQueue> getMessageSendingQueueSupplier() {
        return this.messageSendingQueueSupplier;
    }

    @Override
    public @NonNull MessageTagManager getMessageTagManager() {
        return this.messageTagManager;
    }

    @Override
    public @NonNull String getName() {
        return this.name;
    }

    @Override
    public @NonNull String getNick() {
        return this.currentNick;
    }

    @Override
    public @NonNull String getRealName() {
        return this.realName;
    }

    @Override
    public void setRealName(@NonNull String realName) {
        this.realName = realName;
    }

    @Override
    public @NonNull NetworkHandler getNetworkHandler() {
        return this.networkHandler;
    }

    @Override
    public ServerInfo.@NonNull WithManagement getServerInfo() {
        return this.serverInfo;
    }

    @Override
    public @NonNull Optional<User> getUser() {
        return this.actorTracker.getTrackedUser(this.getNick());
    }

    @Override
    public @NonNull Optional<User> getUser(@NonNull String nick) {
        return this.actorTracker.getTrackedUser(Sanity.nullCheck(nick, "Nick"));
    }

    @Override
    public @NonNull Optional<User> getUser(User.@NonNull Id id) {
        return this.actorTracker.getTrackedUser(Sanity.nullCheck(id, "Id"));
    }

    @Override
    public @NonNull Optional<ModeStatusList<UserMode>> getUserModes() {
        Map<Character, ModeStatus<UserMode>> modes = this.userModes;
        return (modes == null) ? Optional.empty() : Optional.of(DefaultModeStatusList.of(modes.values()));
    }

    @Override
    public void knockChannel(@NonNull String channelName) {
        this.knockChannel(channelName, this.defaultMessageMap.getDefault(DefaultMessageType.KNOCK).orElse(null));
    }

    @Override
    public void knockChannel(@NonNull String channelName, @Nullable String message) {
        Sanity.safeMessageCheck(channelName, "Channel");
        if (message == null) {
            this.sendRawLine("KNOCK " + channelName);
        } else {
            this.sendRawLine("KNOCK " + channelName + " :" + Sanity.safeMessageCheck(message, "Knock message"));
        }
    }

    @Override
    public void setModeInfoTracking(@NonNull String channel, @NonNull ChannelMode mode, boolean track) {
        Sanity.nullCheck(channel, "Channel");
        Sanity.nullCheck(mode, "Mode");
        Sanity.truthiness(mode.getType() == ChannelMode.Type.A_MASK, "Mode type must be A, found " + mode.getType());
        Sanity.truthiness((mode.getChar() == 'b') || (mode.getChar() == 'e') || (mode.getChar() == 'I') || (mode.getChar() == 'q'), "Only modes b, e, I, and q supported");
        Channel tracked = this.actorTracker.getTrackedChannel(channel)
                .orElseThrow(() -> new IllegalStateException("Not currently in channel " + channel));
        this.actorTracker.trackChannelMode(tracked.getName(), mode, track);
    }

    @Override
    public void removeChannel(@NonNull String channelName) {
        this.removeChannelPlease(channelName, this.defaultMessageMap.getDefault(DefaultMessageType.PART).orElse(null));
    }

    @Override
    public void removeChannel(@NonNull String channelName, @Nullable String reason) {
        this.removeChannelPlease(channelName, reason);
    }

    private void removeChannelPlease(@NonNull String channelName, @Nullable String reason) {
        Sanity.truthiness(this.serverInfo.isValidChannel(channelName), "Invalid channel name " + channelName);
        if (reason != null) {
            Sanity.safeMessageCheck(reason, "Part reason");
        }
        this.channelsIntended.remove(channelName);
        this.channelKeys.remove(channelName);
        this.sendRawLine("PART " + channelName + (reason != null ? (" :" + reason) : ""));
    }

    @Override
    public void sendCtcpMessage(@NonNull String target, @NonNull String message) {
        Sanity.safeMessageCheck(target, "Target");
        Sanity.safeMessageCheck(message);
        Sanity.noSpaces(target, "Target");
        this.sendRawLine("PRIVMSG " + target + " :" + CtcpUtil.toCtcp(message));
    }

    @Override
    public void sendCtcpReply(@NonNull String target, @NonNull String message) {
        Sanity.safeMessageCheck(target, "Target");
        Sanity.safeMessageCheck(message);
        Sanity.noSpaces(target, "Target");
        this.sendRawLine("NOTICE " + target + " :" + CtcpUtil.toCtcp(message));
    }

    @Override
    public void sendMessage(@NonNull String target, @NonNull String message) {
        Sanity.safeMessageCheck(target, "Target");
        Sanity.safeMessageCheck(message);
        Sanity.noSpaces(target, "Target");
        this.sendRawLine("PRIVMSG " + target + " :" + message);
    }

    @Override
    public void sendMultiLineMessage(@NonNull String target, @NonNull String message, @NonNull Cutter cutter) {
        Sanity.nullCheck(target, "Target");
        Sanity.nullCheck(message, "Message");
        Sanity.nullCheck(cutter, "Cutter");
        cutter.split(message, this.getRemainingLength("PRIVMSG", target)).forEach(line -> this.sendMessage(target, line));
    }

    @Override
    public void sendMultiLineNotice(@NonNull String target, @NonNull String message, @NonNull Cutter cutter) {
        Sanity.nullCheck(target, "Target");
        Sanity.nullCheck(message, "Message");
        Sanity.nullCheck(cutter, "Cutter");
        cutter.split(message, this.getRemainingLength("NOTICE", target)).forEach(line -> this.sendNotice(target, line));
    }

    private int getRemainingLength(@NonNull String type, @NonNull String target) {
        // :nick!name@host PRIVMSG/NOTICE TARGET :MESSAGE\r\n
        // So that's two colons, three spaces, CR, and LF. 7 chars.
        // 512 - 7 = 505
        // Then, drop the user's full name (nick!name@host) and target
        // If self name is unknown, let's just do 100 for now
        // This will only happen for messages prior to getting a self WHOIS
        // Lastly drop the PRIVMSG or NOTICE length
        return 505 - this.getUser().map(user -> user.getName().length()).orElse(100) - target.length() - type.length();
    }

    @Override
    public @Nullable Path getSecureKey() {
        return this.secureKey;
    }

    @Override
    public @Nullable Path getSecureKeyCertChain() {
        return this.secureKeyCertChain;
    }

    @Override
    public @Nullable String getSecureKeyPassword() {
        return this.secureKeyPassword;
    }

    @Override
    public @Nullable TrustManagerFactory getSecureTrustManagerFactory() {
        return this.secureTrustManagerFactory;
    }

    @Override
    public boolean isBotModeRequested() {
        return this.botModeRequested;
    }

    @Override
    public boolean isSecureHostnameVerification() {
        return this.secureHostnameVerification;
    }

    @Override
    public @NonNull HostWithPort getServerAddress() {
        return this.serverAddress;
    }

    @Override
    public @NonNull Optional<ProxyType> getProxyType() {
        return Optional.ofNullable(this.proxyType);
    }

    @Override
    public @NonNull Optional<HostWithPort> getProxyAddress() {
        return Optional.ofNullable(this.proxyAddress);
    }

    @Override
    public void sendNotice(@NonNull String target, @NonNull String message) {
        Sanity.safeMessageCheck(target, "Target");
        Sanity.safeMessageCheck(message);
        Sanity.noSpaces(target, "Target");
        this.sendRawLine("NOTICE " + target + " :" + message);
    }

    @Override
    public void sendRawLine(@NonNull String message) {
        this.sendRawLine(message, false, false);
    }

    @Override
    public void sendRawLineAvoidingDuplication(@NonNull String message) {
        this.sendRawLine(message, false, true);
    }

    @Override
    public void sendRawLineImmediately(@NonNull String message) {
        this.sendRawLine(message, true, false);
    }

    private void sendRawLine(@NonNull String message, boolean priority, boolean avoidDuplicates) {
        Sanity.safeMessageCheck(message);
        String body = message;
        if (!message.isEmpty() && (message.charAt(0) == '@')) {
            int space = message.indexOf(' ');
            if (space == -1) {
                throw new IllegalArgumentException("Message has tags but no command");
            }
            // Tag data (between '@' and the space) is at most 4094 bytes
            int tagBytes = message.substring(1, space).getBytes(StandardCharsets.UTF_8).length;
            if (tagBytes > 4094) {
                throw new IllegalArgumentException("Message tags too long: " + tagBytes + " bytes");
            }
            body = message.substring(space + 1);
        }
        // The rest of the line is at most 512 bytes including crlf
        int bodyBytes = body.getBytes(StandardCharsets.UTF_8).length;
        if (bodyBytes > 510) {
            throw new IllegalArgumentException("Message too long: " + bodyBytes + " bytes");
        }
        synchronized (this.messageSendingLock) {
            if (priority) {
                this.messageSendingImmediate.queue(message);
            } else if (!avoidDuplicates || !this.messageSendingScheduled.contains(message)) {
                this.messageSendingScheduled.queue(message);
            }
        }
    }

    @Override
    public void setExceptionListener(@Nullable Consumer<Exception> listener) {
        if (listener == null) {
            this.exceptionListener.removeConsumer();
        } else {
            this.exceptionListener.setConsumer(listener);
        }
    }

    @Override
    public void setDefaultMessageMap(@NonNull DefaultMessageMap defaults) {
        Sanity.nullCheck(defaults, "Defaults");
        this.defaultMessageMap = defaults;
    }

    @Override
    public void setInputListener(@Nullable Consumer<String> listener) {
        if (listener == null) {
            this.inputListener.removeConsumer();
        } else {
            this.inputListener.setConsumer(listener);
        }
    }

    @Override
    public void setMessageCutter(@NonNull Cutter cutter) {
        this.messageCutter = Sanity.nullCheck(cutter, "Cutter");
    }

    @Override
    public void setMessageSendingQueueSupplier(@NonNull Function<Client.WithManagement, ? extends MessageSendingQueue> supplier) {
        this.messageSendingQueueSupplier = Sanity.nullCheck(supplier, "Supplier");
        synchronized (this.messageSendingLock) {
            MessageSendingQueue newQueue = this.getMessageSendingQueueSupplier().apply(this);
            this.messageSendingScheduled.shutdown().forEach(newQueue::queue);
            Optional<Consumer<String>> consumer = this.messageSendingScheduled.getConsumer();
            this.messageSendingScheduled = newQueue;
            if (this.isSending && consumer.isPresent()) {
                this.messageSendingScheduled.beginSending(consumer.get());
            }
        }
    }

    @Override
    public void setNetworkHandler(@NonNull NetworkHandler networkHandler) {
        this.networkHandler = Sanity.nullCheck(networkHandler, "Network handler");
    }

    @Override
    public void setNick(@NonNull String nick) {
        Sanity.nullCheck(nick, "Nick");
        this.goalNick = Sanity.nickCheck(nick.trim());
        this.sendNickChange(this.goalNick);
    }

    @Override
    public void setOutputListener(@Nullable Consumer<String> listener) {
        if (listener == null) {
            this.outputListener.removeConsumer();
        } else {
            this.outputListener.setConsumer(listener);
        }
    }

    @Override
    public void shutdown() {
        this.shutdownInternal(this.defaultMessageMap.getDefault(DefaultMessageType.QUIT).orElse(null));
    }

    @Override
    public void shutdown(@Nullable String reason) {
        if (reason != null) {
            Sanity.safeMessageCheck(reason, "Quit reason");
        }
        this.shutdownInternal(reason);
    }

    private void shutdownInternal(@Nullable String reason) {
        this.processor.interrupt();

        this.messageSendingImmediate.shutdown();
        this.messageSendingScheduled.shutdown();

        if (this.connection != null) { // In case shutdown is called while building.
            this.connection.shutdown(reason, false);
        }

        // Shut these down last, so they get any last firings
        this.exceptionListener.shutdown();
        this.inputListener.shutdown();
        this.outputListener.shutdown();
    }

    @Override
    public @NonNull String toString() {
        return new ToStringer(this).add("name", this.getName()).add("server", this.serverAddress).toString();
    }

    /**
     * Queue up a line for processing.
     *
     * @param line line to be processed
     */
    @Override
    public void processLine(@NonNull String line) {
        final HandledInput split = this.splitLine(line);
        if (split == null) {
            return;
        }
        if (split instanceof ParsedInput(String _, String _, String _, String command) && command.startsWith("PING ")) {
            this.sendRawLineImmediately("PONG " + command.substring(5));
        } else {
            this.processor.queue(split);
        }
    }

    private @Nullable HandledInput splitLine(@NonNull String line) {
        final int len = line.length();
        int position = this.skipSpaces(line, 0);
        if (position == len) { // Why?
            return null;
        }

        String tags = "";
        if (line.charAt(position) == '@') {
            int end = line.indexOf(' ', position);
            if (end == -1) {
                return this.except(line, "Server sent a message without a commandAndParameters");
            }
            if ((end - position) < 2) {
                return this.except(line, "Server sent an empty tag section");
            }
            tags = line.substring(position + 1, end);
            position = this.skipSpaces(line, end);
        }

        String source = "";
        if ((position < len) && (line.charAt(position) == ':')) {
            int end = line.indexOf(' ', position);
            if (end == -1) {
                return this.except(line, "Server sent a message without a commandAndParameters");
            }
            source = line.substring(position + 1, end);
            position = this.skipSpaces(line, end);
        }

        if (position == len) {
            return this.except(line, "Server sent a message without a commandAndParameters");
        }
        if (line.charAt(position) == ':') {
            return this.except(line, "Server sent a message without a command");
        }
        return new ParsedInput(line, tags, source, (position == 0) ? line : line.substring(position));
    }

    private ExceptionalInput except(String line, String message) {
        return new ExceptionalInput(() -> new KittehServerMessageException(new DefaultServerMessage(line, List.of()), message));
    }

    private int skipSpaces(@NonNull String line, int position) {
        while ((position < line.length()) && (line.charAt(position) == ' ')) {
            position++;
        }
        return position;
    }

    @Override
    public @NonNull ActorTracker getActorTracker() {
        return this.actorTracker;
    }

    @Override
    public boolean isConnectionAlive() {
        return (this.connection != null) && this.connection.isAlive();
    }

    @Override
    public @NonNull Listener<String> getInputListener() {
        return this.inputListener;
    }

    @Override
    public @NonNull Set<String> getIntendedChannels() {
        CISet intended = new CISet(this);
        intended.addAll(this.channelsIntended);
        return Collections.unmodifiableSet(intended);
    }

    @Override
    public void removeIntendedChannel(@NonNull String channel) {
        Sanity.nullCheck(channel, "Channel");
        this.channelsIntended.remove(channel);
        this.channelKeys.remove(channel);
    }

    @Override
    public boolean resolvePendingJoin(@NonNull String channel) {
        Sanity.nullCheck(channel, "Channel");
        return this.pendingJoins.resolve(channel);
    }

    @Override
    public @NonNull Listener<String> getOutputListener() {
        return this.outputListener;
    }

    @Override
    public @NonNull String getRequestedNick() {
        return this.requestedNick;
    }

    @Override
    public void connect() {
        synchronized (this.connectLock) {
            this.connectInternal();
        }
    }

    private void connectInternal() {
        if (this.isConnectionAlive()) {
            throw new IllegalStateException("Client is already connecting");
        }

        boolean registrationQueued = this.lastSentUser != null && this.messageSendingImmediate.contains(this.lastSentUser);
        if (!registrationQueued) {
            this.processor.queue(ResetInput.RESET);
        }
        this.connection = this.networkHandler.connect(this);
        if (registrationQueued) {
            return;
        }

        // If we have WebIRC information, send it before everything.
        // "The WEBIRC command MUST be the first command sent from the WebIRC gateway to the IRC server and MUST be sent before capability negotiation."
        // https://ircv3.net/specs/extensions/webirc.html
        if (this.webircPassword != null) {
            this.sendRawLineImmediately("WEBIRC " + this.webircPassword + ' ' + this.webircGateway + ' ' + this.webircHost + ' ' + this.webircIP.getHostAddress());
        }

        this.sendRawLineImmediately("CAP LS 302");

        // If the server has a password, send that along before USER and NICK.
        String password = this.serverPassword;
        if (password != null) {
            this.sendRawLineImmediately("PASS " + (password.contains(" ") ? ":" : "") + password);
        }

        // Initial USER and NICK messages. Let's just assume we want +iw (send 8)
        this.sendRawLineImmediately(this.lastSentUser = "USER " + this.userString + " 8 * :" + this.realName);
        this.sendNickChange(this.goalNick);
    }

    @Override
    public void beginMessageSendingImmediate(@NonNull Consumer<String> consumer) {
        synchronized (this.messageSendingLock) {
            this.messageSendingImmediate.beginSending(line -> {
                this.pendingJoins.lineSent(line);
                consumer.accept(line);
            });
        }
    }

    @Override
    public void pauseMessageSending() {
        synchronized (this.messageSendingLock) {
            this.isSending = false;
            this.messageSendingImmediate.pause();
            this.messageSendingScheduled.pause();
        }
    }

    @Override
    public void ping() {
        this.sendRawLine("PING " + this.pingPurr[this.pingPurrCount++ % this.pingPurr.length]); // Connection's asleep, post cat sounds
    }

    @Override
    public void sendNickChange(@NonNull String newNick) {
        this.requestedNick = newNick;
        this.sendRawLineImmediately("NICK " + newNick);
    }

    @Override
    public void setCurrentNick(@NonNull String nick) {
        this.currentNick = nick;
    }

    @Override
    public void setServerAddress(@NonNull HostWithPort address) {
        this.serverAddress = address;
    }

    @Override
    public void setUserModes(@NonNull ModeStatusList<UserMode> userModes) {
        this.userModes = Collections.unmodifiableMap(userModes.getAll().stream().collect(Collectors.toMap(modeStatus -> modeStatus.getMode().getChar(), Function.identity())));
    }

    @Override
    public void startSending() {
        this.connection.startPing();
        synchronized (this.messageSendingLock) {
            this.isSending = true;
            this.messageSendingScheduled.beginSending(this.messageSendingImmediate::queue);
        }
    }

    @Override
    public void updateUserModes(@NonNull ModeStatusList<UserMode> userModes) {
        Map<Character, ModeStatus<UserMode>> current = this.userModes;
        Map<Character, ModeStatus<UserMode>> modes = (current == null) ? new HashMap<>() : new HashMap<>(current);
        for (ModeStatus<UserMode> status : userModes.getAll()) {
            if (status.getAction() == ModeStatus.Action.ADD) {
                modes.put(status.getMode().getChar(), status);
            } else {
                modes.remove(status.getMode().getChar());
            }
        }
        this.userModes = Collections.unmodifiableMap(modes);
    }

    @Override
    public void reconnect() {
        this.connection.shutdown(DefaultMessageType.RECONNECT, true);
    }

    @Override
    public void reconnect(@Nullable String reason) {
        this.connection.shutdown(reason, true);
    }

    @Override
    public boolean isSecureConnection() {
        return this.secure;
    }

    private void handleReset() {
        this.account = null;
        this.batchHold.clear();
        this.nestedBatchHold.clear();
        this.pendingJoins.clear();
        this.actorTracker.reset();
        this.capabilityManager.reset();
        this.serverInfo = this.serverInfoSupplier.apply(this);
        // (Re)join intended channels once registered. On the first connection these are usually
        // already queued by addChannel, so this only adds ones that aren't.
        if (this.autoJoinChannels) {
            this.joinIntendedChannels();
        }
    }

    @SuppressWarnings("UnnecessaryLabelOnBreakStatement")
    private void handleLine(final DefaultClient.@NonNull ParsedInput input) {
        final String line = input.line();
        final List<MessageTag> tags = input.tags().isEmpty() ? List.of() : this.messageTagManager.getCapabilityTags(input.tags());
        final Actor actor = this.actorTracker.getActor(input.source());
        final String command = input.commandAndParameters();

        String commandString = null;
        List<String> parameters = new ArrayList<>();

        int position = 0;
        int next;
        boolean noParamsWithColon = true;
        free:
        while ((next = command.indexOf(' ', position)) != -1) {
            if (command.charAt(position) == ':') {
                position++;
                noParamsWithColon = false;
                /* I've got to */
                break free;
            } else if (position != next) {
                String bit = command.substring(position, next);
                if (commandString == null) {
                    commandString = bit;
                } else {
                    parameters.add(bit);
                }
            }
            position = next + 1;
        }
        if (position != command.length()) {
            String bit = command.substring((noParamsWithColon && (command.charAt(position) == ':')) ? (position + 1) : position);
            if (commandString == null) {
                commandString = bit;
            } else {
                parameters.add(bit);
            }
        }

        ClientReceiveServerMessageEvent event;
        if (this.isNumeric(commandString)) {
            int numeric = Integer.parseInt(commandString);
            event = new ClientReceiveNumericEvent(this, new DefaultServerMessage.NumericCommand(numeric, line, tags), actor, commandString, numeric, parameters);
        } else {
            event = new ClientReceiveCommandEvent(this, new DefaultServerMessage.StringCommand(commandString, line, tags), actor, commandString, parameters);
        }

        if (this.holdForBatch(event)) {
            return;
        }

        this.sendLineEvent(event);
    }

    /**
     * Holds the event in a batch if it is tagged with one being held.
     *
     * @param event event to check
     * @return true if held
     */
    private boolean holdForBatch(@NonNull ClientReceiveServerMessageEvent event) {
        if (this.batchHold.isEmpty()) {
            return false;
        }
        for (MessageTag batchTag : event.getServerMessage().getTags()) {
            if (CapabilityManager.Defaults.BATCH.equals(batchTag.getName())) {
                if (batchTag.getValue().isPresent()) {
                    String ref = batchTag.getValue().get();
                    BatchReferenceTag tag = this.batchHold.get(ref);
                    if (tag == null) {
                        // Inside a nested batch, whose start is held in an outer batch
                        tag = this.nestedBatchHold.get(ref);
                    }
                    if (tag != null) {
                        // A nested batch starting: its messages go to the same held batch, to keep their order
                        List<String> parameters = event.getParameters();
                        if (CapabilityManager.Defaults.BATCH.equalsIgnoreCase(event.getCommand()) && !parameters.isEmpty() && (parameters.getFirst().length() > 1) && (parameters.getFirst().charAt(0) == '+')) {
                            this.nestedBatchHold.put(parameters.getFirst().substring(1), tag);
                        }
                        tag.addEvent(event);
                        this.eventManager.callEvent(new ClientBatchMessageEvent(this, event.getSource(), tag));
                        return true;
                    }
                }
                // else improper batch, or intentionally ignored via event
                break;
            }
        }
        return false;
    }

    private boolean isNumeric(@NonNull String command) {
        if (command.length() != 3) {
            return false;
        }
        for (int i = 0; i < 3; i++) {
            char c = command.charAt(i);
            if ((c < '0') || (c > '9')) {
                return false;
            }
        }
        return true;
    }

    private void sendLineEvent(@NonNull ClientReceiveServerMessageEvent event) {
        List<String> parameters = event.getParameters();
        KittehServerMessageException exception = null;
        onThroughToTheOtherSide:
        if (CapabilityManager.Defaults.BATCH.equalsIgnoreCase(event.getCommand())) {
            if (parameters.isEmpty() || (parameters.getFirst().length() < 2)) {
                exception = new KittehServerMessageException(event.getServerMessage(), "Server sent a BATCH without sufficient information: Missing name and type.");
                // Tried to run, tried to hide,
                break onThroughToTheOtherSide;
            }
            char plusOrMinus = parameters.get(0).charAt(0);
            String refTag = parameters.get(0).substring(1);
            if (plusOrMinus == '+') {
                if (event.getParameters().size() < 2) {
                    exception = new KittehServerMessageException(event.getServerMessage(), "Server sent a BATCH without sufficient information: Missing type.");
                    // But can you still recall, the time we cried
                    break onThroughToTheOtherSide;
                }
                String type = parameters.get(1);
                List<String> batchParameters = new ArrayList<>(parameters.subList(2, parameters.size()));
                BatchReferenceTag tag = new BatchReferenceTag(refTag, type, batchParameters);
                ClientBatchStartEvent batchEvent = new ClientBatchStartEvent(this, event.getSource(), tag);
                this.eventManager.callEvent(batchEvent);
                if (!batchEvent.isReferenceTagIgnored()) {
                    this.batchHold.put(refTag, tag);
                }
            } else if (plusOrMinus == '-') {
                BatchReferenceTag tag = this.batchHold.remove(refTag);
                if (tag != null) {
                    this.nestedBatchHold.values().removeIf(held -> held == tag);
                    this.eventManager.callEvent(new ClientBatchEndEvent(this, event.getSource(), tag));
                    // Nested batches start during this replay and hold their own messages
                    for (ClientReceiveServerMessageEvent heldEvent : tag.getEvents()) {
                        if (!this.holdForBatch(heldEvent)) {
                            this.sendLineEvent(heldEvent);
                        }
                    }
                }
            } else {
                exception = new KittehServerMessageException(event.getServerMessage(), "Server sent a BATCH without sufficient information: Missing +/-.");
            }
        }

        if (exception != null) {
            throw exception;
        }

        this.eventManager.callEvent(event);
    }

    @Override
    public @NonNull Commands commands() {
        return this.commands;
    }
}
