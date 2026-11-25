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
package org.kitteh.irc.client.library.defaults.element.mode;

import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.kitteh.irc.client.library.Client;
import org.kitteh.irc.client.library.element.mode.ChannelMode;
import org.kitteh.irc.client.library.element.mode.ChannelUserMode;
import org.kitteh.irc.client.library.element.mode.Mode;
import org.kitteh.irc.client.library.element.mode.ModeStatus;
import org.kitteh.irc.client.library.element.mode.ModeStatusList;
import org.kitteh.irc.client.library.element.mode.UserMode;
import org.kitteh.irc.client.library.util.Sanity;
import org.kitteh.irc.client.library.util.ToStringer;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A default list of mode statuses.
 *
 * @param <ModeType> type of modes being listed
 */
public class DefaultModeStatusList<ModeType extends Mode> implements ModeStatusList<ModeType> {
    /**
     * Creates a list from a given string input such as "+o Kittens".
     *
     * @param client client for which this list exists
     * @param string string to parse
     * @return list
     * @throws IllegalArgumentException if malformed or containing unknown modes
     */
    public static @NonNull DefaultModeStatusList<ChannelMode> fromChannel(@NonNull Client client, @NonNull String string) {
        return DefaultModeStatusList.fromChannel(client, string, problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    /**
     * Creates a list from a given string input such as "+o Kittens",
     * skipping modes the client doesn't know. Whether unknown modes took a
     * parameter is worked out from the parameter count. If that can't be
     * done, every mode from the first unknown mode on that takes a
     * parameter is skipped, and modes without one are still kept.
     *
     * @param client client for which this list exists
     * @param string string to parse
     * @param problemReporter receives a description of each skipped mode
     * @return list
     * @throws IllegalArgumentException if malformed
     */
    public static @NonNull DefaultModeStatusList<ChannelMode> fromChannel(@NonNull Client client, @NonNull String string, @NonNull Consumer<String> problemReporter) {
        Map<Character, ChannelMode> modes = new HashMap<>();
        client.getServerInfo().getChannelModes().forEach(mode -> modes.put(mode.getChar(), mode));
        client.getServerInfo().getChannelUserModes().forEach(mode -> modes.put(mode.getChar(), mode));
        return DefaultModeStatusList.from(string, modes, problemReporter);
    }

    /**
     * Creates a list from a given string input such as "+iZ".
     *
     * @param client client for which this list exists
     * @param string string to parse
     * @return list
     */
    public static @NonNull DefaultModeStatusList<UserMode> fromUser(@NonNull Client client, @NonNull String string) {
        Map<Character, UserMode> modes = new HashMap<>();
        client.getServerInfo().getUserModes().forEach(mode -> modes.put(mode.getChar(), mode));
        // User modes are always type D, so ones missing from 004 can still be parsed
        for (char modeChar : string.split(" ", 2)[0].toCharArray()) {
            if ((modeChar != '+') && (modeChar != '-')) {
                modes.computeIfAbsent(modeChar, c -> new DefaultUserMode(client, c));
            }
        }
        return DefaultModeStatusList.from(string, modes, problem -> {
            throw new IllegalArgumentException(problem);
        });
    }

    private static <ModeType extends Mode> @NonNull DefaultModeStatusList<ModeType> from(@NonNull String string, @NonNull Map<Character, ModeType> modes, @NonNull Consumer<String> problemReporter) {
        Sanity.safeMessageCheck(string, "String");
        List<ModeStatus<ModeType>> list = new ArrayList<>();
        String[] args = string.split(" ");
        Boolean unknownTakesParameter = DefaultModeStatusList.unknownTakesParameter(args, modes);
        StringBuilder skipped = null; // Once parameters can't be lined up, only modes without one are kept
        int currentArg = -1;
        while (++currentArg < args.length) {
            String changes = args[currentArg];
            if (changes.isEmpty() || !((changes.charAt(0) == '+') || (changes.charAt(0) == '-'))) {
                throw new IllegalArgumentException("Mode change does not start with + or -");
            }
            ModeStatus.Action action = null; // Immediately changed because of lines immediately above and the switch below.
            for (char modeChar : changes.toCharArray()) {
                switch (modeChar) {
                    case '+':
                        action = ModeStatus.Action.ADD;
                        break;
                    case '-':
                        action = ModeStatus.Action.REMOVE;
                        break;
                    default:
                        ModeType mode = modes.get(modeChar);
                        if (mode == null) {
                            if (unknownTakesParameter == null) {
                                skipped = ((skipped == null) ? new StringBuilder() : skipped).append(action.getChar()).append(modeChar);
                                break;
                            }
                            problemReporter.accept("Skipped unknown mode " + action.getChar() + modeChar + (unknownTakesParameter ? (" with parameter " + args[++currentArg]) : ""));
                            break;
                        }
                        String target = null;
                        if (DefaultModeStatusList.takesParameter(mode, action)) {
                            if (skipped != null) {
                                skipped.append(action.getChar()).append(modeChar);
                                break;
                            }
                            if (++currentArg >= args.length) {
                                throw new IllegalArgumentException("Missing parameter for mode " + action.getChar() + modeChar);
                            }
                            target = args[currentArg];
                        }
                        list.add((target == null) ? new DefaultModeStatus<>(action, mode) : new DefaultModeStatus<>(action, mode, target));
                }
            }
            if (skipped != null) {
                problemReporter.accept("Skipped " + skipped + " with parameters " + Arrays.toString(Arrays.copyOfRange(args, currentArg + 1, args.length)) + ", unable to tell which unknown modes take parameters");
                return DefaultModeStatusList.of(list);
            }
        }
        return DefaultModeStatusList.of(list);
    }

    // Server-sent A, B, and C modes always have their parameters, so the count shows if the unknown modes in the first mode string all took one or none did
    private static @Nullable Boolean unknownTakesParameter(@NonNull String[] args, @NonNull Map<Character, ? extends Mode> modes) {
        int unknown = 0;
        int extraParameters = args.length - 1;
        ModeStatus.Action action = null;
        for (char modeChar : args[0].toCharArray()) {
            if ((modeChar == '+') || (modeChar == '-')) {
                action = (modeChar == '+') ? ModeStatus.Action.ADD : ModeStatus.Action.REMOVE;
            } else if (!modes.containsKey(modeChar)) {
                unknown++;
            } else if (DefaultModeStatusList.takesParameter(modes.get(modeChar), action)) {
                extraParameters--;
            }
        }
        return (extraParameters == 0) ? Boolean.FALSE : ((extraParameters == unknown) ? Boolean.TRUE : null);
    }

    private static boolean takesParameter(@NonNull Mode mode, ModeStatus.@Nullable Action action) {
        return (mode instanceof ChannelMode) && ((mode instanceof ChannelUserMode) || ((action == ModeStatus.Action.ADD) ? ((ChannelMode) mode).getType().isParameterRequiredOnSetting() : ((ChannelMode) mode).getType().isParameterRequiredOnRemoval()));
    }

    /**
     * Creates a list of the given statuses.
     *
     * @param statuses statuses
     * @param <ModeType> type of modes being listed
     * @return list
     */
    @SafeVarargs
    public static @NonNull <ModeType extends Mode> DefaultModeStatusList<ModeType> of(@NonNull ModeStatus<ModeType>... statuses) {
        Sanity.nullCheck(statuses, "Statuses");
        Sanity.truthiness((statuses.length <= 1) || (Arrays.stream(statuses).map(ModeStatus::getClient).distinct().count() == 1), "Statuses must all be from one client");
        return new DefaultModeStatusList<>(Arrays.asList(statuses));
    }

    /**
     * Creates a list of the given statuses.
     *
     * @param statuses statuses
     * @param <ModeType> type of modes being listed
     * @return list
     */
    public static @NonNull <ModeType extends Mode> DefaultModeStatusList<ModeType> of(@NonNull Collection<ModeStatus<ModeType>> statuses) {
        Sanity.nullCheck(statuses, "Statuses");
        List<ModeStatus<ModeType>> list = new ArrayList<>(statuses);
        Sanity.truthiness((list.size() <= 1) || (list.stream().map(ModeStatus::getClient).distinct().count() == 1), "Statuses must all be from one client");
        return new DefaultModeStatusList<>(list);
    }

    private final List<ModeStatus<ModeType>> statuses;

    private DefaultModeStatusList(List<ModeStatus<ModeType>> statuses) {
        this.statuses = statuses;
    }

    @Override
    public boolean contains(@NonNull ModeType mode) {
        Sanity.nullCheck(mode, "Mode");
        return this.statuses.stream().anyMatch(status -> status.getMode().equals(mode));
    }

    @Override
    public boolean containsMode(char mode) {
        return this.statuses.stream().anyMatch(status -> status.getMode().getChar() == mode);
    }

    @Override
    public @NonNull List<ModeStatus<ModeType>> getByMode(@NonNull ModeType mode) {
        Sanity.nullCheck(mode, "Mode");
        return this.statuses.stream().filter(status -> status.getMode().equals(mode)).toList();
    }

    @Override
    public @NonNull List<ModeStatus<ModeType>> getByMode(char mode) {
        return this.statuses.stream().filter(status -> status.getMode().getChar() == mode).toList();
    }

    @Override
    public @NonNull List<ModeStatus<ModeType>> getAll() {
        return Collections.unmodifiableList(this.statuses);
    }

    @Override
    public @NonNull String getAsString() {
        StringBuilder modes = new StringBuilder(this.statuses.size() * 2);
        StringBuilder parameters = new StringBuilder(100); // Golly, that's arbitrary.
        ModeStatus.Action action = null;
        for (ModeStatus<ModeType> change : this.statuses) {
            if ((action == null) || (action != change.getAction())) {
                action = change.getAction();
                modes.append(action.getChar());
            }
            modes.append(change.getMode().getChar());
            Optional<String> parameter = change.getParameter();
            parameter.ifPresent(s -> parameters.append(' ').append(s));
        }
        return modes.toString() + parameters;
    }

    @Override
    public @NonNull String toString() {
        return new ToStringer(this).add("list", this.statuses).toString();
    }
}
