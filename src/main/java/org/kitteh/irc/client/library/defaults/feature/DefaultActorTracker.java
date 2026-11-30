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
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.util.CIKeyMap;
import org.kitteh.irc.client.library.util.CISet;
import org.kitteh.irc.client.library.util.ToStringer;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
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

    /**
     * Caches a snapshot, built on whichever thread asks for it, while
     * changes happen on the input thread.
     * <p>
     * Each change increments a generation counter after changing fields,
     * without locking, and a snapshot is tagged with the generation read
     * before building it. A snapshot whose generation is no longer current
     * isn't served, so one built from old data and cached after a change
     * is rebuilt on the next request. Reading the counter (volatile) before
     * any fields also makes the input thread's changes visible to the
     * building thread.
     *
     * @param <T> snapshot type
     */
    private class IrcStaleable<T extends Staleable> extends IrcActor {
        private record Cached<T>(@NonNull T snapshot, long generation) {
        }

        private final AtomicLong generation = new AtomicLong();
        private volatile @Nullable Cached<T> cached;

        IrcStaleable(@NonNull String name) {
            super(name);
        }

        /**
         * Gets if the given snapshot isn't the current one.
         *
         * @param potentiallyStale snapshot
         * @return true if stale
         */
        boolean isStale(@NonNull Object potentiallyStale) {
            Cached<T> current = this.cached;
            return (current == null) || (current.generation() != this.generation.get()) || (current.snapshot() != potentiallyStale);
        }

        /**
         * Marks the current snapshot stale. Call after changing the state
         * snapshots are built from.
         */
        void markStale() {
            this.generation.incrementAndGet();
        }

        // Synchronized only so concurrent requests don't build twice; markStale doesn't wait on it
        synchronized @NonNull T snapshot(@NonNull Supplier<T> supplier) {
            long generation = this.generation.get();
            Cached<T> current = this.cached;
            if ((current != null) && (current.generation() == generation)) {
                return current.snapshot();
            }
            T built = supplier.get();
            this.cached = new Cached<>(built, generation);
            return built;
        }
    }

    /**
     * A nick with its lowercase form, so it's lowercased once when looked up
     * in several channels.
     *
     * @param nick nick
     * @param lower nick lowercased with the mapping
     * @param mapping case mapping used
     */
    private record NickKey(@NonNull String nick, @NonNull String lower, @NonNull CaseMapping mapping) {
    }

    /**
     * A channel's members: their nicks and modes, and the {@link
     * Channel.Member} last built for each. A change to one member drops only
     * that member's cached Member, so a new channel snapshot only builds the
     * members that changed. Members are kept in a list with a lowercase nick
     * index, updated in place on join, part and nick change; snapshots share
     * the index until membership changes.
     * <p>
     * The lock is only held briefly and never while calling other objects,
     * as building a Member builds a user snapshot, which reads tables.
     */
    private static final class MemberTable {
        /**
         * A consistent copy of the table for building a snapshot.
         *
         * @param nicks nicks in order
         * @param modes each member's modes, copied only where there's no cached Member
         * @param members cached Members, null where one must be built
         * @param index lowercase nick to position
         * @param mapping case mapping of the index
         * @param version table version, to store built Members against
         */
        record View(@NonNull String[] nicks, @Nullable Set<ChannelUserMode>[] modes, Channel.@Nullable Member[] members,
                    @NonNull Map<String, Integer> index, @NonNull CaseMapping mapping, long version) {
        }

        private final List<String> nicks = new ArrayList<>();
        private final List<String> lowerNicks = new ArrayList<>();
        private final List<Set<ChannelUserMode>> modes = new ArrayList<>();
        private final List<Channel.@Nullable Member> members = new ArrayList<>();
        private final Map<String, Integer> index = new HashMap<>();
        private @Nullable Map<String, Integer> publishedIndex;
        private @Nullable CaseMapping mapping;
        private long version;

        private void ensureMapping(@NonNull CaseMapping mapping) {
            if (!mapping.equals(this.mapping)) {
                this.mapping = mapping;
                this.index.clear();
                // Nicks that differed under the old mapping can be equal under the new one, which the server
                // treats as one nick. Keep the first listed, so every listed member can be found by nick.
                int kept = 0;
                for (int i = 0; i < this.nicks.size(); i++) {
                    String lower = mapping.toLowerCase(this.nicks.get(i));
                    if (this.index.putIfAbsent(lower, kept) == null) {
                        this.nicks.set(kept, this.nicks.get(i));
                        this.lowerNicks.set(kept, lower);
                        this.modes.set(kept, this.modes.get(i));
                        this.members.set(kept, this.members.get(i));
                        kept++;
                    }
                }
                for (int last = this.nicks.size() - 1; last >= kept; last--) {
                    this.nicks.remove(last);
                    this.lowerNicks.remove(last);
                    this.modes.remove(last);
                    this.members.remove(last);
                }
                this.membershipChanged();
            }
        }

        private void membershipChanged() {
            this.publishedIndex = null;
            this.version++;
        }

        private @Nullable Integer find(@NonNull NickKey key) {
            this.ensureMapping(key.mapping());
            return this.index.get(key.lower());
        }

        private int add(@NonNull NickKey key, @NonNull Set<ChannelUserMode> modes) {
            int position = this.nicks.size();
            this.nicks.add(key.nick());
            this.lowerNicks.add(key.lower());
            this.modes.add(modes);
            this.members.add(null);
            this.index.put(key.lower(), position);
            this.membershipChanged();
            return position;
        }

        private void removeAt(int position) {
            this.index.remove(this.lowerNicks.get(position));
            int last = this.nicks.size() - 1;
            if (position != last) {
                // Swap the last member into the gap, so removal doesn't shift everyone
                this.nicks.set(position, this.nicks.get(last));
                this.lowerNicks.set(position, this.lowerNicks.get(last));
                this.modes.set(position, this.modes.get(last));
                this.members.set(position, this.members.get(last));
                this.index.put(this.lowerNicks.get(position), position);
            }
            this.nicks.remove(last);
            this.lowerNicks.remove(last);
            this.modes.remove(last);
            this.members.remove(last);
            this.membershipChanged();
        }

        synchronized boolean contains(@NonNull NickKey key) {
            return this.find(key) != null;
        }

        synchronized @NonNull List<String> nicks() {
            return new ArrayList<>(this.nicks);
        }

        synchronized @Nullable Set<ChannelUserMode> getModes(@NonNull NickKey key) {
            Integer position = this.find(key);
            return (position == null) ? null : Set.copyOf(this.modes.get(position));
        }

        synchronized boolean hasModes(@NonNull NickKey key) {
            Integer position = this.find(key);
            return (position != null) && !this.modes.get(position).isEmpty();
        }

        /**
         * Sets a member's modes, adding them if not a member.
         *
         * @param key nick
         * @param modes modes
         * @return true if added
         */
        synchronized boolean setModes(@NonNull NickKey key, @NonNull Set<ChannelUserMode> modes) {
            Integer position = this.find(key);
            if (position == null) {
                this.add(key, new HashSet<>(modes));
                return true;
            }
            // The latest spelling the server sent wins; the lowercase form, and so the index, is unchanged
            this.nicks.set(position, key.nick());
            this.modes.set(position, new HashSet<>(modes));
            this.members.set(position, null);
            this.version++;
            return false;
        }

        /**
         * Adds or removes a mode, adding the nick as a member if not one.
         *
         * @param key nick
         * @param mode mode
         * @param add true to add the mode, false to remove it
         * @return true if the nick was added as a member
         */
        synchronized boolean changeMode(@NonNull NickKey key, @NonNull ChannelUserMode mode, boolean add) {
            Integer position = this.find(key);
            boolean added = position == null;
            if (added) {
                position = this.add(key, new HashSet<>());
            }
            if (add) {
                this.modes.get(position).add(mode);
            } else {
                this.modes.get(position).remove(mode);
            }
            this.members.set(position, null);
            this.version++;
            return added;
        }

        synchronized boolean remove(@NonNull NickKey key) {
            Integer position = this.find(key);
            if (position == null) {
                return false;
            }
            this.removeAt(position);
            return true;
        }

        synchronized void rename(@NonNull NickKey oldKey, @NonNull NickKey newKey) {
            Integer position = this.find(oldKey);
            if (position == null) {
                return;
            }
            this.ensureMapping(newKey.mapping());
            Integer existing = this.index.get(newKey.lower());
            if ((existing != null) && !existing.equals(position)) {
                // Out of sync: the new nick was already listed; it's replaced
                int last = this.nicks.size() - 1;
                this.removeAt(existing);
                if (position == last) {
                    position = existing;
                }
            }
            this.index.remove(this.lowerNicks.get(position));
            this.nicks.set(position, newKey.nick());
            this.lowerNicks.set(position, newKey.lower());
            this.index.put(newKey.lower(), position);
            this.members.set(position, null);
            this.membershipChanged();
        }

        /**
         * Drops the cached Member for a nick, if a member.
         *
         * @param key nick
         * @return true if a member
         */
        synchronized boolean invalidate(@NonNull NickKey key) {
            Integer position = this.find(key);
            if (position == null) {
                return false;
            }
            this.members.set(position, null);
            // Even with nothing cached, a snapshot being built now may hold an old copy of this member
            this.version++;
            return true;
        }

        synchronized void invalidateAll() {
            Collections.fill(this.members, null);
            this.version++;
        }

        @SuppressWarnings("unchecked")
        synchronized @NonNull View view(@NonNull CaseMapping mapping) {
            this.ensureMapping(mapping);
            int size = this.nicks.size();
            Set<ChannelUserMode>[] modes = (Set<ChannelUserMode>[]) new Set<?>[size];
            Channel.Member[] members = this.members.toArray(new Channel.Member[size]);
            for (int i = 0; i < size; i++) {
                if (members[i] == null) {
                    modes[i] = Set.copyOf(this.modes.get(i));
                }
            }
            if (this.publishedIndex == null) {
                this.publishedIndex = Collections.unmodifiableMap(new HashMap<>(this.index));
            }
            return new View(this.nicks.toArray(new String[size]), modes, members, this.publishedIndex, mapping, this.version);
        }

        /**
         * Caches Members built from a view, unless the table has changed since.
         *
         * @param version the view's version
         * @param built Members in the view's order
         */
        synchronized void store(long version, Channel.@NonNull Member @NonNull [] built) {
            if (version == this.version) {
                for (int i = 0; i < built.length; i++) {
                    this.members.set(i, built[i]);
                }
            }
        }
    }

    class IrcChannel extends IrcStaleable<DefaultChannel> {
        private final Map<Character, ModeStatus<ChannelMode>> channelModes = new HashMap<>();
        private final Map<Character, List<ModeInfo>> modeInfoLists = new HashMap<>();
        private final Set<Character> trackedModes = new HashSet<>();
        private final MemberTable members = new MemberTable();
        private final Object whoLock = new Object();
        // Guards channelModes, modeInfoLists, trackedModes and the topic, changed on the input thread and copied for snapshots
        private final Object stateLock = new Object();
        private volatile ISupportParameter.@Nullable Prefix memberPrefix;
        private Comparator<ChannelUserMode> memberModeComparator = Comparator.comparing(ChannelUserMode::getChar);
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
            this.commands = new DefaultChannel.DefaultChannelCommands(DefaultActorTracker.this.client, channel);
        }

        void setListReceived() {
            this.fullListReceived = true;
            this.markStale();
        }

        void setListInProgress() {
            synchronized (this.whoLock) {
                this.lastWho = System.currentTimeMillis();
            }
        }

        private void setTracked(boolean tracked) {
            this.tracked = tracked;
            this.members.nicks().forEach(DefaultActorTracker.this::staleUser);
            this.markStale();
        }

        void setTopic(@NonNull String topic) {
            synchronized (this.stateLock) {
                this.topic = topic;
                this.topicTime = null;
                this.topicSetter = null;
            }
            this.markStale();
        }

        void setTopic(long time, @NonNull Actor actor) {
            synchronized (this.stateLock) {
                this.topicTime = Instant.ofEpochMilli(time);
                this.topicSetter = actor;
            }
            this.markStale();
        }

        @Override
        @NonNull DefaultChannel snapshot() {
            if (DefaultActorTracker.this.queryChannelInformation) {
                synchronized (this.whoLock) {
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
            if (DefaultActorTracker.this.client.getServerInfo().getISupportParameter("PREFIX", ISupportParameter.Prefix.class).orElse(null) != this.memberPrefix) {
                this.markStale();
            }
            return super.snapshot(() -> {
                List<ModeStatus<ChannelMode>> channelModeList;
                Map<Character, List<ModeInfo>> modeInfoLists = new HashMap<>();
                DefaultChannelTopic topic;
                synchronized (this.stateLock) {
                    channelModeList = new ArrayList<>(this.channelModes.values());
                    for (Map.Entry<Character, List<ModeInfo>> entry : this.modeInfoLists.entrySet()) {
                        modeInfoLists.put(entry.getKey(), List.copyOf(entry.getValue()));
                    }
                    topic = new DefaultChannelTopic(this.topicTime, this.topic, this.topicSetter);
                }
                ModeStatusList<ChannelMode> channelModes = DefaultModeStatusList.of(channelModeList);
                ISupportParameter.Prefix prefix = DefaultActorTracker.this.client.getServerInfo().getISupportParameter("PREFIX", ISupportParameter.Prefix.class).orElse(null);
                if (prefix != this.memberPrefix) {
                    // Members' modes are sorted by PREFIX, so rebuild them all when it changes
                    this.memberPrefix = prefix;
                    this.memberModeComparator = (prefix == null) ? Comparator.comparing(ChannelUserMode::getChar) : Comparator.comparingInt(prefix.getModes()::indexOf);
                    this.members.invalidateAll();
                }
                MemberTable.View view = this.members.view(DefaultActorTracker.this.client.getServerInfo().getCaseMapping());
                Channel.Member[] built = view.members();
                List<IrcUser> builtUsers = new ArrayList<>();
                List<User> builtUserSnapshots = new ArrayList<>();
                boolean changed = false;
                for (int i = 0; i < built.length; i++) {
                    if (built[i] == null) {
                        SortedSet<ChannelUserMode> modes = new TreeSet<>(this.memberModeComparator);
                        modes.addAll(view.modes()[i]);
                        IrcUser user = DefaultActorTracker.this.trackedUsers.get(view.nicks()[i]);
                        User userSnapshot = (user == null) ? null : user.snapshot();
                        if (user != null) {
                            builtUsers.add(user);
                            builtUserSnapshots.add(userSnapshot);
                        }
                        built[i] = new DefaultChannel.DefaultMember(view.nicks()[i], modes, userSnapshot);
                        changed = true;
                    }
                }
                boolean usersCurrent = true;
                for (int i = 0; usersCurrent && (i < builtUsers.size()); i++) {
                    usersCurrent = !builtUsers.get(i).isStale(builtUserSnapshots.get(i));
                }
                if (changed && usersCurrent) {
                    // Not caching members whose user changed while building; the change also made this channel stale
                    this.members.store(view.version(), built);
                }
                return new DefaultChannel(DefaultActorTracker.this.client, this.getName(), topic,
                        channelModes, modeInfoLists, Collections.unmodifiableList(Arrays.asList(built)), view.mapping(), view.index(),
                        this.fullListReceived, this.tracked, this.commands);
            });
        }

        void trackMode(@NonNull ChannelMode mode, boolean track) {
            boolean added;
            boolean removed = false;
            synchronized (this.stateLock) {
                added = track && this.trackedModes.add(mode.getChar());
                if (added) {
                    // Empty until the list arrives; changes seen before then are added to it
                    this.modeInfoLists.put(mode.getChar(), new ArrayList<>());
                } else if (!track && this.trackedModes.remove(mode.getChar())) {
                    this.modeInfoLists.remove(mode.getChar());
                    removed = true;
                }
            }
            if (added || removed) {
                this.markStale();
            }
            if (added) {
                // Request the mode list (bans, quiets, etc)
                new ChannelModeCommand(DefaultActorTracker.this.client, this.getName()).add(ModeStatus.Action.ADD, mode).execute();
            }
        }

        void setModeInfoList(char character, @NonNull List<ModeInfo> modeInfoList) {
            synchronized (this.stateLock) {
                if (!this.trackedModes.contains(character)) {
                    return;
                }
                // Copied, as the given list may be shared (e.g. with an event) and this one is changed later
                this.modeInfoLists.put(character, new ArrayList<>(modeInfoList));
            }
            this.markStale();
        }

        void trackModeInfo(boolean add, @NonNull ModeInfo modeInfo) {
            synchronized (this.stateLock) {
                char character = modeInfo.getMode().getChar();
                if (!this.trackedModes.contains(character)) {
                    return;
                }
                List<ModeInfo> list = this.modeInfoLists.computeIfAbsent(character, c -> new ArrayList<>());
                if (add) {
                    list.add(modeInfo);
                } else {
                    list.removeIf(info -> modeInfo.getMask().equals(info.getMask()));
                }
            }
            this.markStale();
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
            NickKey key = DefaultActorTracker.this.key(nickname);
            if (!this.members.hasModes(key) && this.members.setModes(key, modes)) {
                // Newly listed, so the user's channels changed
                DefaultActorTracker.this.staleUser(nickname);
            }
            this.markStale();
        }

        void trackUserModeAdd(@NonNull String nick, @NonNull ChannelUserMode mode) {
            this.changeUserMode(nick, mode, true);
        }

        void trackUserModeRemove(@NonNull String nick, @NonNull ChannelUserMode mode) {
            this.changeUserMode(nick, mode, false);
        }

        private void changeUserMode(@NonNull String nick, @NonNull ChannelUserMode mode, boolean add) {
            if (this.members.changeMode(DefaultActorTracker.this.key(nick), mode, add)) {
                // Wasn't listed, so the user's channels changed
                DefaultActorTracker.this.staleUser(nick);
            }
            this.markStale();
        }

        private void trackUserNick(@NonNull NickKey oldKey, @NonNull NickKey newKey) {
            this.members.rename(oldKey, newKey);
            this.markStale();
        }

        void trackUserPart(@NonNull String nick) {
            this.members.remove(DefaultActorTracker.this.key(nick));
            DefaultActorTracker.this.checkUserForTracking(nick);
            DefaultActorTracker.this.staleUser(nick);
            this.markStale();
        }

        private void setModes(@NonNull String nick, @NonNull Set<ChannelUserMode> modes) {
            this.members.setModes(DefaultActorTracker.this.key(nick), modes);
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
            synchronized (this.stateLock) {
                statusList.getAll().stream().filter(status -> !(status.getMode() instanceof ChannelUserMode) && (status.getMode().getType() != ChannelMode.Type.A_MASK)).forEach(status -> {
                    if (status.getAction() == ModeStatus.Action.ADD) {
                        this.channelModes.put(status.getMode().getChar(), status);
                    } else {
                        this.channelModes.remove(status.getMode().getChar());
                    }
                });
            }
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
            NickKey key = DefaultActorTracker.this.key(this.nick);
            for (IrcChannel channel : DefaultActorTracker.this.trackedChannels.values()) {
                if (channel.members.invalidate(key)) {
                    channel.markStale();
                }
            }
        }

        @Override
        @NonNull DefaultUser snapshot() {
            return super.snapshot(() -> {
                Set<String> chanSet = new CISet(DefaultActorTracker.this.client);
                NickKey key = DefaultActorTracker.this.key(this.nick);
                for (IrcChannel channel : DefaultActorTracker.this.trackedChannels.values()) {
                    if (channel.members.contains(key)) {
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

    private volatile boolean queryChannelInformation = true;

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
        Set<ChannelUserMode> modes = (ch == null) ? null : ch.members.getModes(this.key(nick));
        return (modes == null) ? Set.of() : modes;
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
            ircUser.markStale(); // Members already listed by nick now have a user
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
        NickKey oldKey = this.key(oldNick);
        NickKey newKey = this.key(newNick);
        this.trackedChannels.values().forEach(channel -> channel.trackUserNick(oldKey, newKey));
        // A snapshot built since setNick, before the channels were renamed, lists none of them
        user.markStale();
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
            ch.members.nicks().forEach(this::checkUserForTracking);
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
        if (this.client.getServerInfo().getCaseMapping().areEqualIgnoringCase(nick, this.client.getNick())) {
            return;
        }
        NickKey key = this.key(nick);
        if (this.trackedChannels.values().stream().noneMatch(channel -> channel.members.contains(key))) {
            IrcUser removed = this.trackedUsers.remove(nick);
            if (removed != null) {
                this.untrackUser(removed);
            }
        }
    }

    /**
     * Ends tracking of a user already removed from the nick map, so their
     * ID no longer finds them.
     *
     * @param user user
     */
    private void untrackUser(@NonNull IrcUser user) {
        if (user.id != null) {
            this.trackedUsersById.remove(user.id);
        }
        user.markStale();
    }

    private @NonNull NickKey key(@NonNull String nick) {
        CaseMapping mapping = this.client.getServerInfo().getCaseMapping();
        return new NickKey(nick, mapping.toLowerCase(nick), mapping);
    }

    private void staleUser(String nick) {
        IrcUser user = this.trackedUsers.get(nick);
        if (user != null) {
            user.markStale();
        }
    }
}
