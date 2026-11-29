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
package org.kitteh.irc.client.library.defaults.element;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.command.ChannelModeCommand;
import org.kitteh.irc.client.library.command.KickCommand;
import org.kitteh.irc.client.library.command.TopicCommand;
import org.kitteh.irc.client.library.element.Channel;
import org.kitteh.irc.client.library.element.User;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.element.mode.ModeInfo;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.feature.CaseMapping;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.SortedSet;

/**
 * Default Channel implementation.
 */
public class DefaultChannel extends DefaultStaleable implements Channel {
    /**
     * Default channel commands.
     */
    public static class DefaultChannelCommands implements Channel.Commands {
        private final String channel;
        private final Client client;

        /**
         * Constructs for the given channel.
         *
         * @param client client
         * @param channel channel name
         */
        public DefaultChannelCommands(@NonNull Client client, @NonNull String channel) {
            this.client = client;
            this.channel = channel;
        }

        @Override
        public @NonNull ChannelModeCommand mode() {
            return new ChannelModeCommand(this.client, this.channel);
        }

        @Override
        public @NonNull KickCommand kick() {
            return new KickCommand(this.client, this.channel);
        }

        @Override
        public @NonNull TopicCommand topic() {
            return new TopicCommand(this.client, this.channel);
        }
    }

    /**
     * Default channel member.
     */
    public static class DefaultMember implements Channel.Member {
        private final String nick;
        private final SortedSet<ChannelUserMode> modes;
        private final @Nullable User user;

        /**
         * Constructs the member.
         *
         * @param nick nick
         * @param modes channel modes, most powerful first
         * @param user user, if known
         */
        public DefaultMember(@NonNull String nick, @NonNull SortedSet<ChannelUserMode> modes, @Nullable User user) {
            this.nick = nick;
            this.modes = Collections.unmodifiableSortedSet(modes);
            this.user = user;
        }

        @Override
        public @NonNull String getNick() {
            return this.nick;
        }

        @Override
        public @NonNull SortedSet<ChannelUserMode> getModes() {
            return this.modes;
        }

        @Override
        public @NonNull Optional<User> getUser() {
            return Optional.ofNullable(this.user);
        }

        @Override
        public @NonNull String toString() {
            return new ToStringer(this).add("nick", this.nick).add("modes", this.modes).add("user", this.user != null).toString();
        }
    }

    private final ModeStatusList<ChannelMode> channelModes;
    private final Map<Character, List<ModeInfo>> modeInfoLists;
    private final List<Member> members;
    private final CaseMapping caseMapping;
    private final Map<String, Integer> memberIndex;
    private final boolean complete;
    private final boolean joined;
    private final Topic topic;
    private final DefaultChannelCommands commands;

    /**
     * Constructs the channel snapshot. The member index can be shared by
     * snapshots of the same membership. Neither the member list nor the
     * index is copied, so they must not be changed afterward.
     *
     * @param client client
     * @param name channel name
     * @param topic topic
     * @param channelModes channel modes
     * @param modeInfoLists modeinfolists
     * @param members who is in the channel
     * @param caseMapping case mapping the index's keys were lowercased with
     * @param memberIndex each member's nick, lowercased, to its position in
     * members
     * @param complete true if WHO completed
     * @param joined true if the client is in the channel
     * @param commands commands object
     */
    public DefaultChannel(Client.@NonNull WithManagement client, @NonNull String name, @NonNull Topic topic,
                          @NonNull ModeStatusList<ChannelMode> channelModes,
                          @NonNull Map<Character, List<ModeInfo>> modeInfoLists,
                          @NonNull List<Member> members, @NonNull CaseMapping caseMapping, @NonNull Map<String, Integer> memberIndex,
                          boolean complete, boolean joined, @NonNull DefaultChannelCommands commands) {
        super(client, name);
        this.complete = complete;
        this.joined = joined;
        this.channelModes = channelModes;
        this.topic = topic;
        this.commands = commands;
        this.modeInfoLists = modeInfoLists;
        this.members = members;
        this.caseMapping = caseMapping;
        this.memberIndex = memberIndex;
    }

    @Override
    public boolean equals(Object o) {
        // RFC 2812 section 1.3 'Channel names are case insensitive.'
        return (o instanceof DefaultChannel) && (((DefaultChannel) o).getClient() == this.getClient()) && ((Channel) o).getLowerCaseName().equals(this.getLowerCaseName());
    }

    @Override
    public @NonNull String getMessagingName() {
        return this.getName();
    }

    @Override
    public @NonNull Optional<List<ModeInfo>> getModeInfoList(@NonNull ChannelMode mode) {
        Sanity.nullCheck(mode, "Mode");
        Sanity.truthiness(mode.getType() == ChannelMode.Type.A_MASK, "Mode type must be A, found " + mode.getType());
        return Optional.ofNullable(this.modeInfoLists.get(mode.getChar()));
    }

    @Override
    public @NonNull ModeStatusList<ChannelMode> getModes() {
        return this.channelModes;
    }

    @Override
    public @NonNull List<Member> getMembers() {
        return this.members;
    }

    @Override
    public @NonNull Optional<Member> getMember(@NonNull String nick) {
        Sanity.nullCheck(nick, "Nick");
        CaseMapping current = this.getClient().getServerInfo().getCaseMapping();
        if (!current.equals(this.caseMapping)) {
            // The server's case mapping changed after this snapshot was built
            return this.members.stream().filter(member -> current.areEqualIgnoringCase(nick, member.getNick())).findFirst();
        }
        Integer position = this.memberIndex.get(this.caseMapping.toLowerCase(nick));
        return (position == null) ? Optional.empty() : Optional.of(this.members.get(position));
    }

    @Override
    public @NonNull Topic getTopic() {
        return this.topic;
    }

    @Override
    public boolean hasCompleteUserData() {
        return this.complete;
    }

    @Override
    public boolean isJoined() {
        return this.joined;
    }

    @Override
    public @NonNull Commands commands() {
        return this.commands;
    }

    @Override
    public int hashCode() {
        // RFC 2812 section 1.3 'Channel names are case insensitive.'
        return (this.getLowerCaseName().hashCode() * 2) + this.getClient().hashCode();
    }

    @Override
    public @NonNull String toString() {
        return new ToStringer(this).add("client", this.getClient()).add("name", this.getName()).add("joined", this.joined).add("complete", this.complete).add("members", this.members.size()).toString();
    }
}
