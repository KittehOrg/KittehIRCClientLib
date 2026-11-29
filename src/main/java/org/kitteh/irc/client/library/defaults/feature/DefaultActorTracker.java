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
package org.kitteh.irc.client.library.defaults.feature;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.command.ChannelModeCommand;
import org.kitteh.irc.client.library.defaults.element.DefaultActor;
import org.kitteh.irc.client.library.defaults.element.DefaultChannel;
import org.kitteh.irc.client.library.defaults.element.DefaultChannelTopic;
import org.kitteh.irc.client.library.defaults.element.DefaultServer;
import org.kitteh.irc.client.library.defaults.element.DefaultUser;
import org.kitteh.irc.client.library.defaults.element.mode.DefaultModeStatusList;
import org.kitteh.irc.client.library.defaults.listener.DefaultWhoListener;
import org.kitteh.irc.client.library.element.Actor;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.ISupportParameter;
import org.kitteh.irc.client.library.element.Staleable;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.element.mode.ModeInfo;
import org.kitteh.irc.client.library.element.mode.ModeStatus;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.feature.ActorTracker;
import org.kitteh.irc.client.library.util.CIKeyMap;
import org.kitteh.irc.client.library.util.CISet;
import org.kitteh.irc.client.library.util.ToStringer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Default implementation of {@link ActorTracker}.
 */
public class DefaultActorTracker implements ActorTracker {
    private class IrcActor {
        private String name;

        private IrcActor(@NonNull String name) {
            this.name = name;
        }

        @NonNull String getName() {
            return this.name;
        }

        void setName(@NonNull String name) {
            this.name = name;
        }

        @NonNull DefaultActor snapshot() {
            return new DefaultActor(DefaultActorTracker.this.client, this.name);
        }

        @Override
        public @NonNull String toString() {
            return new ToStringer(this).toString();
        }
    }

    private class IrcStaleable<T extends Staleable> extends IrcActor {
        private @Nullable T snapshot;

        IrcStaleable(@NonNull String name) {
            super(name);
        }

        boolean isStale(@NonNull Object potentiallyStale) {
            return this.snapshot != potentiallyStale;
        }

        void markStale() {
            this.snapshot = null;
        }

        boolean hasSnapshot() {
            return this.snapshot != null;
        }

        synchronized @NonNull T snapshot(@NonNull Supplier<T> supplier) {
            if (this.snapshot != null) {
                return this.snapshot;
            }
            return this.snapshot = supplier.get();
        }
    }

    class IrcChannel extends IrcStaleable<DefaultChannel> {
        private final Map<Character, ModeStatus<ChannelMode>> channelModes = new HashMap<>();
        private final Map<Character, List<ModeInfo>> modeInfoLists = new HashMap<>();
        private final Set<Character> trackedModes = new HashSet<>();
        private final Map<String, Set<ChannelUserMode>> modes;
        private final DefaultChannel.DefaultChannelCommands commands;
        private volatile boolean fullListReceived;
        private long lastWho = System.currentTimeMillis();
        private int whoRetries;
        private String topic;
        private @Nullable Actor topicSetter;
        private @Nullable Instant topicTime;
        private volatile boolean tracked;

        private IrcChannel(@NonNull String channel) {
            super(channel);
            this.modes = new CIKeyMap<>(DefaultActorTracker.this.client);
            this.commands = new DefaultChannel.DefaultChannelCommands(DefaultActorTracker.this.client, channel);
        }

        void setListReceived() {
            this.fullListReceived = true;
            this.markStale();
        }

        void setListInProgress() {
            synchronized (this.modes) {
                this.lastWho = System.currentTimeMillis();
            }
        }

        private void setTracked(boolean tracked) {
            this.tracked = tracked;
            this.modes.keySet().forEach(DefaultActorTracker.this::staleUser);
            this.markStale();
        }

        void setTopic(@NonNull String topic) {
            this.topic = topic;
            this.topicTime = null;
            this.topicSetter = null;
            this.markStale();
        }

        void setTopic(long time, @NonNull Actor actor) {
            this.topicTime = Instant.ofEpochMilli(time);
            this.topicSetter = actor;
            this.markStale();
        }

        @Override
        @NonNull DefaultChannel snapshot() {
            if (DefaultActorTracker.this.queryChannelInformation) {
                synchronized (this.modes) {
                    if (this.tracked && !this.fullListReceived && (this.whoRetries < MAX_WHO_RETRIES)) {
                        long now = System.currentTimeMillis();
                        // Back off, giving up if the server never completes the list,
                        // e.g. it ignores the WHOX token or answers with RPL_TRYAGAIN and no RPL_ENDOFWHO.
                        if ((now - this.lastWho) > (WHO_RETRY_DELAY << this.whoRetries)) {
                            this.lastWho = now;
                            this.whoRetries++;
                            DefaultActorTracker.this.client.sendRawLineAvoidingDuplication(DefaultWhoListener.getChannelWhoCommand(DefaultActorTracker.this.client, this.getName()));
                        }
                    }
                }
            }
            return super.snapshot(() -> {
                ModeStatusList<ChannelMode> channelModes = DefaultModeStatusList.of(this.channelModes.values());
                this.trackedModes.stream()
                        .filter(character -> !this.modeInfoLists.containsKey(character))
                        .forEach(character -> this.modeInfoLists.put(character, Collections.unmodifiableList(new ArrayList<>())));
                Map<Character, List<ModeInfo>> modeInfoLists = new HashMap<>();
                for (Map.Entry<Character, List<ModeInfo>> entry : this.modeInfoLists.entrySet()) {
                    modeInfoLists.put(entry.getKey(), List.copyOf(entry.getValue()));
                }
                Optional<ISupportParameter.Prefix> prefix = DefaultActorTracker.this.client.getServerInfo().getISupportParameter("PREFIX", ISupportParameter.Prefix.class);
                Comparator<ChannelUserMode> comparator = prefix
                        .<Comparator<ChannelUserMode>>map(prefix1 -> Comparator.comparingInt(prefix1.getModes()::indexOf))
                        .orElseGet(() -> Comparator.comparing(ChannelUserMode::getChar));
                List<Channel.Member> members = new ArrayList<>(this.modes.size());
                for (Map.Entry<String, Set<ChannelUserMode>> entry : this.modes.entrySet()) {
                    SortedSet<ChannelUserMode> newSet = new TreeSet<>(comparator);
                    newSet.addAll(entry.getValue());
                    IrcUser user = DefaultActorTracker.this.trackedUsers.get(entry.getKey());
                    members.add(new DefaultChannel.DefaultMember(entry.getKey(), newSet, (user == null) ? null : user.snapshot()));
                }
                return new DefaultChannel(DefaultActorTracker.this.client, this.getName(),
                        new DefaultChannelTopic(IrcChannel.this.topicTime, IrcChannel.this.topic, IrcChannel.this.topicSetter),
                        channelModes, modeInfoLists, members, this.fullListReceived, this.tracked, this.commands);
            });
        }

        void trackMode(@NonNull ChannelMode mode, boolean track) {
            if (track && this.trackedModes.add(mode.getChar())) {
                this.markStale();
                // Request the mode list (bans, quiets, etc)
                new ChannelModeCommand(DefaultActorTracker.this.client, this.getName()).add(ModeStatus.Action.ADD, mode).execute();
            } else if (!track && this.trackedModes.remove(mode.getChar())) {
                this.modeInfoLists.remove(mode.getChar());
                this.markStale();
            }
        }

        void setModeInfoList(char character, @NonNull List<ModeInfo> modeInfoList) {
            if (!this.trackedModes.contains(character)) {
                return;
            }
            this.modeInfoLists.put(character, modeInfoList);
            this.markStale();
        }

        void trackModeInfo(boolean add, @NonNull ModeInfo modeInfo) {
            if (!this.trackedModes.contains(modeInfo.getMode().getChar())) {
                return;
            }
            if (add) {
                this.modeInfoLists.get(modeInfo.getMode().getChar()).add(modeInfo);
            } else {
                Iterator<ModeInfo> iterator = this.modeInfoLists.get(modeInfo.getMode().getChar()).iterator();
                while (iterator.hasNext()) {
                    if (modeInfo.getMask().equals(iterator.next().getMask())) {
                        iterator.remove();
                        return;
                    }
                }
            }
        }

        void trackUser(@NonNull User user, @NonNull Set<ChannelUserMode> modes) {
            DefaultActorTracker.this.trackUser(user);
            this.setModes(user.getNick(), modes);
            this.markStale();
            DefaultActorTracker.this.staleUser(user.getNick());
        }

        void trackNick(@NonNull String nick, @NonNull Set<ChannelUserMode> modes) {
            String nickname = nick;
            int index;
            if ((index = nick.indexOf('!')) >= 0) { // userhost-in-names
                nickname = nick.substring(0, index);
                if (!DefaultActorTracker.this.trackedUsers.containsKey(nickname)) {
                    IrcUser user = DefaultActorTracker.this.getUserByName(nick);
                    if (user != null) {
                        DefaultActorTracker.this.trackUser(user.snapshot());
                    }
                }
            }
            if (!this.modes.containsKey(nickname) || this.modes.get(nickname).isEmpty()) {
                this.setModes(nickname, modes);
            }
            this.markStale();
        }

        void trackUserModeAdd(@NonNull String nick, @NonNull ChannelUserMode mode) {
            this.getModes(nick).add(mode);
            this.markStale();
        }

        void trackUserModeRemove(@NonNull String nick, @NonNull ChannelUserMode mode) {
            this.getModes(nick).remove(mode);
            this.markStale();
        }

        private void trackUserNick(@NonNull String oldNick, @NonNull String newNick) {
            Set<ChannelUserMode> modes = this.modes.remove(oldNick);
            if (modes != null) {
                this.setModes(newNick, modes);
            }
            this.markStale();
        }

        void trackUserPart(@NonNull String nick) {
            this.modes.remove(nick);
            DefaultActorTracker.this.checkUserForTracking(nick);
            DefaultActorTracker.this.staleUser(nick);
            this.markStale();
        }

        private @NonNull Set<ChannelUserMode> getModes(@NonNull String nick) {
            return this.modes.computeIfAbsent(nick, k -> new HashSet<>());
        }

        private void setModes(@NonNull String nick, @NonNull Set<ChannelUserMode> modes) {
            this.modes.put(nick, new HashSet<>(modes));
            this.markStale();
        }

        void updateChannelModes(ModeStatusList<ChannelMode> statusList) {
            statusList.getAll().stream().filter(status -> (status.getMode() instanceof ChannelUserMode) && (status.getParameter().isPresent())).forEach(status -> {
                if (status.getAction() == ModeStatus.Action.ADD) {
                    this.trackUserModeAdd(status.getParameter().get(), (ChannelUserMode) status.getMode());
                } else {
                    this.trackUserModeRemove(status.getParameter().get(), (ChannelUserMode) status.getMode());
                }
            });
            statusList.getAll().stream().filter(status -> !(status.getMode() instanceof ChannelUserMode) && (status.getMode().getType() != ChannelMode.Type.A_MASK)).forEach(status -> {
                if (status.getAction() == ModeStatus.Action.ADD) {
                    this.channelModes.put(status.getMode().getChar(), status);
                } else {
                    this.channelModes.remove(status.getMode().getChar());
                }
            });
            this.markStale();
        }

    }

    class IrcUser extends IrcStaleable<DefaultUser> {
        private String account;
        private @Nullable String awayMessage;
        private String host;
        private String nick;
        private String user;
        private @Nullable Boolean isAway;
        private @Nullable Boolean isBot;
        private String operString;
        private String realName;
        private String server;
        private final User.@Nullable Id id;

        private IrcUser(User.@Nullable Id id, @NonNull String mask, @NonNull String nick, @NonNull String user, @NonNull String host) {
            super(mask);
            this.id = id;
            this.nick = nick;
            this.user = user;
            this.host = host;
        }

        @NonNull String getNick() {
            return this.nick;
        }

        private void setNick(@NonNull String newNick) {
            this.nick = newNick;
            this.updateName();
        }

        void setAccount(@Nullable String account) {
            this.account = account;
            this.markStale();
        }

        void setAway(@Nullable String awayMessage) {
            this.awayMessage = awayMessage;
            this.isAway = awayMessage != null;
            this.markStale();
        }

        void setAway(boolean isAway) {
            this.isAway = isAway;
            if (!isAway) {
                this.awayMessage = null;
            }
            this.markStale();
        }

        void setBot(boolean isBot) {
            if (!Boolean.valueOf(isBot).equals(this.isBot)) {
                this.isBot = isBot;
                this.markStale();
            }
        }

        void setOperString(@Nullable String operString) {
            this.operString = operString;
            this.markStale();
        }

        void setRealName(@NonNull String realName) {
            this.realName = realName;
            this.markStale();
        }

        void setHost(@NonNull String host) {
            this.host = host;
            this.updateName();
        }

        void setUser(@NonNull String user) {
            this.user = user;
            this.updateName();
        }

        void setServer(@NonNull String server) {
            this.server = server;
            this.markStale();
        }

        private void updateName() {
            this.setName(this.nick + '!' + this.user + '@' + this.host);
            this.markStale();
        }

        @Override
        void markStale() {
            super.markStale();
            // Channel snapshots hold snapshots of their users
            for (IrcChannel channel : DefaultActorTracker.this.trackedChannels.values()) {
                if (channel.hasSnapshot() && channel.modes.containsKey(this.nick)) {
                    channel.markStale();
                }
            }
        }

        @Override
        @NonNull DefaultUser snapshot() {
            return super.snapshot(() -> {
                Set<String> chanSet = new CISet(DefaultActorTracker.this.client);
                for (IrcChannel channel : DefaultActorTracker.this.trackedChannels.values()) {
                    if (channel.modes.containsKey(this.nick)) {
                        chanSet.add(channel.getName());
                    }
                }
                return new DefaultUser(DefaultActorTracker.this.client, this.id, this.getName(), this.account,
                        this.awayMessage, this.nick, this.user, this.host, this.isAway, this.operString, this.realName, this.server, chanSet, this.isBot);
            });
        }

    }

    class IrcServer extends IrcActor {
        private IrcServer(@NonNull String name) {
            super(name);
        }

        @Override
        @NonNull DefaultServer snapshot() {
            return new DefaultServer(DefaultActorTracker.this.client, this.getName());
        }
    }

    // Valid nick chars: \w\[]^`{}|-_
    // Pattern unescaped: ([\w\\\[\]\^`\{\}\|\-_]+)!([~\w]+)@([\w\.\-:]+)
    // You know what? Screw it.
    // Let's just do it assuming no IRCD can handle following the rules.
    // New pattern: ([^!@]+)!([^!@]+)@([^!@]+)
    private static final Pattern NICK_PATTERN = Pattern.compile("([^!@]+)!([^!@]+)@([^!@]+)");
    private static final int MAX_WHO_RETRIES = 4;
    private static final long WHO_RETRY_DELAY = 10000;
    private static final Pattern SERVER_PATTERN = Pattern.compile("(?!-)(?:[a-zA-Z\\d\\-]{0,62}[a-zA-Z\\d]\\.){1,126}(?!\\d+)[a-zA-Z\\d]{1,63}");

    private final Client.WithManagement client;

    private final Map<String, IrcChannel> trackedChannels;
    private final Map<String, IrcUser> trackedUsers;
    private final Map<User.Id, IrcUser> trackedUsersById = new ConcurrentHashMap<>();
    private final AtomicLong nextUserId = new AtomicLong();

    private volatile @Nullable String lastServerName;

    private boolean queryChannelInformation = true;

    /**
     * Constructs the tracker.
     *
     * @param client client
     */
    public DefaultActorTracker(Client.@NonNull WithManagement client) {
        this.client = client;
        this.trackedChannels = new CIKeyMap<>(this.client);
        this.trackedUsers = new CIKeyMap<>(this.client);
    }

    @Override
    public @NonNull Actor getActor(@NonNull String name) {
        IrcUser user = this.getUserByName(name);
        if (user != null) {
            return user.snapshot();
        }
        Optional<Channel> channel = this.getTrackedChannel(name);
        if (channel.isPresent()) {
            return channel.get();
        } else if (this.client.getServerInfo().isValidChannelFromServer(name)) {
            return new IrcChannel(name).snapshot();
        }
        if (name.isEmpty() || name.equals(this.lastServerName)) {
            return new IrcServer(name).snapshot();
        }
        // Some servers (e.g. UnrealIRCd for NICK, Solanum for user MODE) send our own nick without user@host
        IrcUser self = this.trackedUsers.get(name);
        if ((self != null) && this.client.getServerInfo().getCaseMapping().areEqualIgnoringCase(name, this.client.getNick())) {
            return self.snapshot();
        }
        if (DefaultActorTracker.SERVER_PATTERN.matcher(name).matches()) {
            this.lastServerName = name;
            return new IrcServer(name).snapshot();
        }
        return new IrcActor(name).snapshot();
    }

    private IrcUser getUserByName(@NonNull String name) {
        Matcher nickMatcher = DefaultActorTracker.NICK_PATTERN.matcher(name);
        if (nickMatcher.matches()) {
            String nick = nickMatcher.group(1);
            IrcUser user = this.trackedUsers.get(nick);
            if (user != null) {
                return user;
            }
            return new IrcUser(null, name, nick, nickMatcher.group(2), nickMatcher.group(3));
        }
        return null;
    }

    @Override
    public @NonNull Optional<Channel> getChannel(@NonNull String channel) {
        Optional<Channel> ch = this.getTrackedChannel(channel);
        if (ch.isPresent()) {
            return ch;
        } else if (this.client.getServerInfo().isValidChannelFromServer(channel)) {
            return Optional.of(new IrcChannel(channel).snapshot());
        }
        return Optional.empty();
    }

    @Override
    public @NonNull Optional<Channel> getTrackedChannel(@NonNull String channel) {
        IrcChannel ch = this.trackedChannels.get(channel);
        return (ch == null) ? Optional.empty() : Optional.of(ch.snapshot());
    }

    @Override
    public boolean isTrackedChannel(@NonNull String channel) {
        return this.trackedChannels.containsKey(channel);
    }

    @Override
    public @NonNull Set<ChannelUserMode> getChannelUserModes(@NonNull String channel, @NonNull String nick) {
        IrcChannel ch = this.trackedChannels.get(channel);
        Set<ChannelUserMode> modes = (ch == null) ? null : ch.modes.get(nick);
        return (modes == null) ? Set.of() : Set.copyOf(modes);
    }

    @Override
    public @NonNull Set<Channel> getTrackedChannels() {
        return this.trackedChannels.values().stream().map(IrcChannel::snapshot).collect(Collectors.toSet());
    }

    @Override
    public @NonNull Optional<User> getTrackedUser(@NonNull String nick) {
        IrcUser u = this.trackedUsers.get(nick);
        return (u == null) ? Optional.empty() : Optional.of(u.snapshot());
    }

    @Override
    public @NonNull Optional<User> getTrackedUser(User.@NonNull Id id) {
        IrcUser u = this.trackedUsersById.get(id);
        return (u == null) ? Optional.empty() : Optional.of(u.snapshot());
    }

    @Override
    public boolean isStale(@NonNull Staleable staleable) {
        if (staleable instanceof Channel) {
            IrcChannel channel = this.trackedChannels.get(((Channel) staleable).getName());
            return (channel == null) || channel.isStale(staleable);
        } else if (staleable instanceof User) {
            IrcUser user = this.trackedUsers.get(((User) staleable).getNick());
            return (user == null) || user.isStale(staleable);
        }
        return true;
    }

    @Override
    public void setChannelListInProgress(@NonNull String channel) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.setListInProgress();
        }
    }

    @Override
    public void setChannelListReceived(@NonNull String channel) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.setListReceived();
        }
    }

    @Override
    public void setChannelModeInfoList(@NonNull String channel, char mode, List<ModeInfo> modeInfo) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.setModeInfoList(mode, modeInfo);
        }
    }

    @Override
    public void setChannelTopic(@NonNull String channel, @NonNull String topic) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.setTopic(topic);
        }
    }

    @Override
    public void setChannelTopicInfo(@NonNull String channel, long time, @NonNull Actor actor) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.setTopic(time, actor);
        }
    }

    @Override
    public void setQueryChannelInformation(boolean query) {
        this.queryChannelInformation = query;
    }

    @Override
    public void setUserAccount(@NonNull String nick, @Nullable String account) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setAccount(account);
        }
    }

    @Override
    public void setUserAway(@NonNull String nick, @Nullable String message) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setAway(message);
        }
    }

    @Override
    public void setUserAway(@NonNull String nick, boolean away) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setAway(away);
        }
    }

    @Override
    public void setUserBot(@NonNull String nick, boolean bot) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setBot(bot);
        }
    }

    @Override
    public void setUserOperString(@NonNull String nick, @Nullable String operString) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setOperString(operString);
        }
    }

    @Override
    public void setUserRealName(@NonNull String nick, @NonNull String realName) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setRealName(realName);
        }
    }

    @Override
    public void setUserServer(@NonNull String nick, @NonNull String server) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setServer(server);
        }
    }

    @Override
    public boolean shouldQueryChannelInformation() {
        return this.queryChannelInformation;
    }

    @Override
    public void trackChannel(@NonNull String channel) {
        IrcChannel existing = this.trackedChannels.get(channel);
        if ((existing == null) || !existing.tracked) {
            IrcChannel ch = new IrcChannel(channel);
            this.trackedChannels.put(channel, ch);
            ch.setTracked(true);
        }
    }

    @Override
    public void trackChannelMode(@NonNull String channel, @NonNull ChannelMode mode, boolean track) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.trackMode(mode, track);
        }
    }

    @Override
    public void trackChannelModeInfo(@NonNull String channel, boolean add, @NonNull ModeInfo modeInfo) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.trackModeInfo(add, modeInfo);
        }
    }

    @Override
    public void trackChannelNick(@NonNull String channel, @NonNull String nick, @NonNull Set<ChannelUserMode> modes) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.trackNick(nick, modes);
        }
    }

    @Override
    public void trackChannelUser(@NonNull String channel, @NonNull User user, @NonNull Set<ChannelUserMode> modes) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.trackUser(user, modes);
        }
    }

    @Override
    public void trackUser(@NonNull User user) {
        if (!this.trackedUsers.containsKey(user.getNick())) {
            User.Id id = new User.Id(this.client, this.nextUserId.incrementAndGet());
            IrcUser ircUser = new IrcUser(id, user.getName(), user.getNick(), user.getUserString(), user.getHost());
            this.trackedUsers.put(user.getNick(), ircUser);
            this.trackedUsersById.put(id, ircUser);
        }
    }

    @Override
    public void trackUserHostnameChange(@NonNull String nick, @NonNull String newHostname) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setHost(newHostname);
        }
    }

    @Override
    public void trackUserNickChange(@NonNull String oldNick, @NonNull String newNick) {
        IrcUser user = this.trackedUsers.remove(oldNick);
        user.setNick(newNick);
        IrcUser replaced = this.trackedUsers.put(newNick, user);
        if ((replaced != null) && (replaced != user)) {
            // Out of sync with the server, which wouldn't allow a nick in use; the old user is gone
            this.untrackUser(replaced);
        }
        this.trackedChannels.values().forEach(channel -> channel.trackUserNick(oldNick, newNick));
    }

    @Override
    public void trackUserRealnameChange(@NonNull String nick, @NonNull String newRealname) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setRealName(newRealname);
        }
    }

    @Override
    public void trackUserPart(@NonNull String channel, @NonNull String nick) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.trackUserPart(nick);
        }
    }

    @Override
    public void trackUserQuit(@NonNull String nick) {
        IrcUser removed = this.trackedUsers.remove(nick);
        if (removed != null) {
            this.untrackUser(removed);
        }
        this.trackedChannels.values().forEach(channel -> channel.trackUserPart(nick));
    }

    @Override
    public void trackUserUserStringChange(@NonNull String nick, @NonNull String newUserString) {
        IrcUser u = this.trackedUsers.get(nick);
        if (u != null) {
            u.setUser(newUserString);
        }
    }

    @Override
    public void unTrackChannel(@NonNull String channel) {
        IrcChannel ch = this.trackedChannels.remove(channel);
        if (ch != null) {
            ch.setTracked(false);
            // Users only seen in this channel can no longer be kept up to date
            new ArrayList<>(ch.modes.keySet()).forEach(this::checkUserForTracking);
        }
    }

    @Override
    public void updateChannelModes(@NonNull String channel, @NonNull ModeStatusList<ChannelMode> statusList) {
        IrcChannel ch = this.trackedChannels.get(channel);
        if (ch != null) {
            ch.updateChannelModes(statusList);
        }
    }

    @Override
    public void reset() {
        // A new connection starts in no channels, knowing no users
        this.trackedChannels.values().forEach(channel -> {
            channel.tracked = false;
            channel.markStale();
        });
        this.trackedChannels.clear();
        this.trackedUsers.values().forEach(IrcUser::markStale);
        this.trackedUsers.clear();
        this.trackedUsersById.clear();
    }

    /**
     * Considers a user for being removed from tracking.
     *
     * @param nick nickname
     */
    private void checkUserForTracking(@NonNull String nick) {
        if (!this.client.getServerInfo().getCaseMapping().areEqualIgnoringCase(nick, this.client.getNick())
                && this.trackedChannels.values().stream().noneMatch(channel -> channel.modes.containsKey(nick))) {
            IrcUser removed = this.trackedUsers.remove(nick);
            if (removed != null) {
                this.untrackUser(removed);
            }
        }
    }

    /**
     * Ends tracking of a user already removed from the nick map, so their
     * Id no longer finds them.
     *
     * @param user user
     */
    private void untrackUser(@NonNull IrcUser user) {
        if (user.id != null) {
            this.trackedUsersById.remove(user.id);
        }
        user.markStale();
    }

    private void staleUser(String nick) {
        IrcUser user = this.trackedUsers.get(nick);
        if (user != null) {
            user.markStale();
        }
    }
}
